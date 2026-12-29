import asyncio
import errno
import json
import os
import signal
import tempfile
import threading

import pytest

from peach import cdp
from peach.cdp import BrowserProcess
from peach.client import chromium_executable, execute_recipe
from peach.lab import serve


def alive(pid):
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    return True


async def test_helpers_that_outlive_the_browser_are_stopped_with_it(tmp_path):
    note = tmp_path / "helper.pid"
    script = tmp_path / "browser-with-helper"
    script.write_text(
        "#!/bin/sh\n"
        "( trap '' TERM; while :; do sleep 0.1; done ) &\n"
        f'echo $! > "{note}"\n'
        "trap 'exit 0' TERM\n"
        "while :; do sleep 0.1; done\n"
    )
    script.chmod(0o755)
    browser = BrowserProcess(script, tmp_path, 0)
    await browser.start()
    helper = None
    try:
        async with asyncio.timeout(10):
            while not note.exists() or not note.read_text().strip():
                await asyncio.sleep(0.05)
        helper = int(note.read_text())
        assert alive(helper)
        await browser.close()
        async with asyncio.timeout(5):
            while alive(helper):
                await asyncio.sleep(0.05)
    finally:
        if helper and alive(helper):
            os.kill(helper, signal.SIGKILL)


async def test_closing_a_browser_that_has_just_gone_is_not_an_error(tmp_path, monkeypatch):
    script = tmp_path / "short-lived"
    script.write_text("#!/bin/sh\nsleep 0.3\n")
    script.chmod(0o755)
    browser = BrowserProcess(script, tmp_path, 0)
    await browser.start()

    def gone(pid, number):
        raise ProcessLookupError(errno.ESRCH, "No such process")

    monkeypatch.setattr(cdp.os, "killpg", gone)
    await browser.close()
    await browser.close()


async def test_a_profile_that_cannot_be_removed_does_not_fail_the_capture(tmp_path, monkeypatch):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    recipe = tmp_path / "recipe.json"
    recipe.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": f"http://127.0.0.1:{server.server_address[1]}/",
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
                "screenshot": False,
                "output": str(tmp_path / "captures"),
                "budget": {"dwell_seconds": 0.5},
            }
        )
    )
    scratch = tmp_path / "scratch"
    scratch.mkdir()
    monkeypatch.setattr(tempfile, "tempdir", str(scratch))

    def refuse(path, *args, **kwargs):
        raise OSError(errno.ENOTEMPTY, "Directory not empty", str(path))

    monkeypatch.setattr(os, "rmdir", refuse)
    try:
        result = await execute_recipe(recipe)
    finally:
        monkeypatch.undo()
        server.shutdown()
        server.server_close()
        thread.join()
    assert result["count"] == 1
    assert os.path.isfile(os.path.join(result["captures"][0]["capture"], "manifest.json"))
