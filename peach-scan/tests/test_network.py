import asyncio
import json

from peach import network
from peach.models import Budget, new_run_id
from peach.storage import Store


class Traffic:
    """A browser whose requests finish before, during and after the dwell."""

    def __init__(self, *_):
        self.handler = None
        self.methods = []

    async def __aenter__(self):
        return self

    async def __aexit__(self, *_):
        pass

    async def finish(self, identity):
        request = {"url": f"http://127.0.0.1/{identity}", "method": "GET"}
        params = {"requestId": identity, "type": "Fetch", "request": request}
        await self.handler({"method": "Network.requestWillBeSent", "params": params})
        await self.handler({"method": "Network.loadingFinished", "params": params})

    async def call(self, method, params=None, timeout=None):
        self.methods.append(method)
        if method == "Page.navigate":
            await self.finish("early")
        if method == "Network.getResponseBody":
            await self.finish("during")  # Another request finishes while a body is read.
            return {"body": params["requestId"]}
        if method == "Page.getResourceTree":
            await self.finish("after")  # The dwell is over by now.
        return {
            "Page.getResourceTree": {"frameTree": {"frame": {"id": "main"}}},
            "DOM.getDocument": {"root": {"nodeId": 1}},
            "DOM.getOuterHTML": {"outerHTML": "<title>page</title>"},
        }.get(method, {})

    async def dwell(self, seconds):
        self.methods.append("dwell")
        await asyncio.sleep(seconds)
        self.methods.append("dwell over")

    def audit(self):
        return []


async def run(tmp_path, monkeypatch):
    browser = Traffic()
    monkeypatch.setattr(network, "JSONSocket", lambda *_: browser)
    store = Store(tmp_path, new_run_id())
    budget = Budget(dwell_seconds=0.1)
    await network.capture("", "http://127.0.0.1/", store, ["127.0.0.1"], True, budget, False)
    return browser, json.loads((store.directory / "network.json").read_text())


async def test_requests_finishing_within_the_dwell_keep_their_bodies(tmp_path, monkeypatch):
    _, records = await run(tmp_path, monkeypatch)
    assert {record["request_id"]: bool(record["body"]) for record in records} == {
        "early": True,
        "during": True,
        "after": False,
    }


async def test_bodies_are_read_during_the_dwell_not_after_it(tmp_path, monkeypatch):
    browser, _ = await run(tmp_path, monkeypatch)
    methods = browser.methods
    reads = [index for index, name in enumerate(methods) if name == "Network.getResponseBody"]
    assert len(reads) == 2
    assert methods.index("dwell") < reads[0] and reads[-1] < methods.index("dwell over")
