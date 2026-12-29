import json
import threading

import pytest

from peach.client import chromium_executable, execute_recipe
from peach.lab import serve
from peach.models import load_recipe


async def test_slow_browser_start_is_not_held_to_the_command_limit(tmp_path):
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    path = tmp_path / "recipe.json"
    recipe = {
        "version": 1,
        "authorized": True,
        "target": f"http://127.0.0.1:{server.server_address[1]}/",
        "allow_hosts": ["127.0.0.1"],
        "allow_local": True,
        "output": str(tmp_path / "captures"),
        "budget": {"dwell_seconds": 0.5, "command_seconds": 5},
    }
    try:
        path.write_text(json.dumps(recipe))
        chrome = chromium_executable(load_recipe(path))
        if chrome is None:
            pytest.skip("An installed Chrome is required")
        slow = tmp_path / "slow-chrome"
        slow.write_text(f'#!/bin/sh\nsleep 6\nexec "{chrome}" "$@"\n')
        slow.chmod(0o755)
        path.write_text(json.dumps({**recipe, "browser_executable": str(slow)}))
        result = await execute_recipe(path)
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    assert result["count"] == 1


async def test_the_browser_binds_its_own_port(tmp_path, monkeypatch):
    from urllib.parse import urlsplit

    from peach import client
    from peach.cdp import BrowserProcess, chosen_port, wait_discovery

    chrome = chromium_executable(type("Recipe", (), {"browser_executable": ""})())
    if chrome is None:
        pytest.skip("An installed Chrome is required")
    browser = BrowserProcess(chrome, tmp_path, 0)
    assert "--remote-debugging-port=0" in browser.arguments
    await browser.start()
    try:
        endpoint = urlsplit(await wait_discovery(0, browser, 60))
    finally:
        await browser.close()
    assert endpoint.port == browser.port == chosen_port(tmp_path) != 0

    asked = []

    class Spy(BrowserProcess):
        def __init__(self, executable, profile, port, **options):
            asked.append(port)
            raise RuntimeError("stop here")

    monkeypatch.setattr(client, "BrowserProcess", Spy)
    recipe = type("Recipe", (), {"browser_executable": str(chrome), "output": str(tmp_path)})()
    with pytest.raises(RuntimeError):
        await client.capture_chromium(recipe, "http://127.0.0.1/")
    assert asked == [0]


@pytest.mark.parametrize("status", [0, 3])
async def test_a_browser_that_exits_is_reported_at_once_with_its_reason(tmp_path, status):
    import time

    from peach.cdp import BrowserProcess, wait_discovery
    from peach.errors import CDPError

    broken = tmp_path / "broken-chrome"
    broken.write_text(f"#!/bin/sh\necho 'cannot open display' >&2\nexit {status}\n")
    broken.chmod(0o755)
    browser = BrowserProcess(broken, tmp_path, 0)
    await browser.start()
    started = time.monotonic()
    try:
        with pytest.raises(CDPError, match=f"status {status}.*cannot open display"):
            await wait_discovery(0, browser, 30)
    finally:
        await browser.close()
    assert time.monotonic() - started < 10
