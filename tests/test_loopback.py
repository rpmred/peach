import asyncio
import json
import socket
import tempfile
import threading
from pathlib import Path

import pytest

from peach.cdp import BrowserProcess, JSONSocket, BASELINE, wait_discovery
from peach.cdp import FORBIDDEN
from peach.lab import serve
from peach.models import Budget, new_run_id
from peach.network import capture
from peach.errors import CDPError
from peach.storage import Store


@pytest.mark.asyncio
async def test_forbidden_methods_are_never_allowed():
    for method in sorted(FORBIDDEN | {"Runtime.enable"}):
        port_socket = socket.socket()
        with port_socket:
            port_socket.bind(("127.0.0.1", 0))
            port = port_socket.getsockname()[1]
        socket_adaptor = JSONSocket(f"ws://127.0.0.1:{port}/devtools/page/test", BASELINE)
        with pytest.raises(CDPError):
            await socket_adaptor.call(method)


@pytest.mark.asyncio
async def test_loopback_html_script_delay_and_dom(tmp_path):
    if not Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome").is_file():
        pytest.skip("A supplied installed Chrome is needed for this actual loopback test")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    port = server.server_address[1]
    profile = tempfile.TemporaryDirectory()
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        cdp_port = probe.getsockname()[1]
    browser = BrowserProcess(
        Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"),
        Path(profile.name),
        cdp_port,
    )
    await browser.start()
    try:
        endpoint = await wait_discovery(cdp_port, browser)
        store = Store(tmp_path, new_run_id())
        async with asyncio.timeout(25):
            result = await capture(
                endpoint,
                f"http://127.0.0.1:{port}/",
                store,
                ["127.0.0.1"],
                True,
                Budget(dwell_seconds=0.8),
                False,
            )
        network = json.loads((store.directory / "network.json").read_text())
        assert result["network_requests"] >= 3
        assert result["body_bytes"] > 0
        commands = json.loads((store.directory / "cdp-commands.json").read_text())
        page = json.loads((store.directory / "page.json").read_text())
        assert any("/collectors/passive.js" in item["url"] for item in network)
        assert any("/beacon" in item["url"] for item in network)
        assert any(item.get("body") for item in network)
        assert page["title"] == "Authorized measurement lab"
        assert "Peach detector laboratory" in (store.directory / "page.html").read_text()
        assert not any(
            item["method"] in FORBIDDEN or item["method"] == "Runtime.enable" for item in commands
        )
    finally:
        await browser.close()
        profile.cleanup()
        server.shutdown()
        server.server_close()
        thread.join()
