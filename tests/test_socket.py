import asyncio
import time

import pytest

from peach import network
from peach.errors import CDPError
from peach.models import Budget, new_run_id
from peach.storage import Store
from support import PAGE, FakeBrowser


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
