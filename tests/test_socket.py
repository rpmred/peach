import asyncio
import time

import pytest
import websockets

from peach import network
from peach.cdp import BASELINE, JSONSocket
from peach.errors import CDPError
from peach.models import Budget, new_run_id
from peach.storage import Store
from support import PAGE, FakeBrowser, Raw


async def test_a_refused_navigation_is_reported_as_itself_and_ends_the_dwell(tmp_path):
    async def respond(request, emit):
        if request["method"] == "Page.navigate":
            asyncio.get_running_loop().call_later(
                0.2,
                lambda: asyncio.ensure_future(
                    emit(
                        "Network.requestWillBeSent",
                        {
                            "requestId": "1",
                            "type": "Document",
                            "request": {"url": "http://elsewhere.test/", "method": "GET"},
                        },
                    )
                ),
            )
        return PAGE.get(request["method"], {})

    async with FakeBrowser(respond) as browser:
        store = Store(tmp_path, new_run_id())
        started = time.monotonic()
        with pytest.raises(CDPError, match="outside authorized target hosts"):
            await network.capture(
                browser.endpoint,
                "http://127.0.0.1/",
                store,
                ["127.0.0.1"],
                True,
                Budget(dwell_seconds=10),
                False,
            )
        assert time.monotonic() - started < 5


async def test_a_connection_lost_while_sending_is_a_protocol_error():
    async def gone(_):
        raise websockets.ConnectionClosedError(None, None)

    async with FakeBrowser() as browser:
        async with JSONSocket(browser.endpoint, BASELINE, 5) as socket:
            socket.socket.send = gone
            with pytest.raises(CDPError, match="connection closed"):
                await socket.call("Page.enable")
            assert socket.audit()[-1] == {
                "method": "Page.enable",
                "sequence": 1,
                "success": False,
                "error": "connection closed",
            }


async def test_a_send_that_never_completes_is_held_to_the_command_limit():
    async def stuck(_):
        await asyncio.sleep(60)

    async with FakeBrowser() as browser:
        async with JSONSocket(browser.endpoint, BASELINE, 0.2) as socket:
            socket.socket.send = stuck
            async with asyncio.timeout(5):
                with pytest.raises(CDPError, match="timed out"):
                    await socket.call("Page.enable")


async def test_a_malformed_reply_is_not_logged_as_a_success():
    async def respond(request, emit):
        return Raw(unexpected=True)

    async with FakeBrowser(respond) as browser:
        async with JSONSocket(browser.endpoint, BASELINE, 5) as socket:
            with pytest.raises(CDPError, match="Malformed"):
                await socket.call("Page.enable")
            assert socket.audit()[-1]["success"] is False
