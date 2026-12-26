import asyncio
import json

from peach import network
from peach.models import Budget, new_run_id
from peach.storage import Store


class LateTraffic:
    """A browser in which another request finishes while bodies are being collected."""

    def __init__(self, *_):
        self.handler = None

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
        if method == "Page.navigate":
            await self.finish("early")
        if method == "Network.getResponseBody":
            await self.finish("late")
            return {"body": params["requestId"]}
        return {
            "Page.getResourceTree": {"frameTree": {"frame": {"id": "main"}}},
            "DOM.getDocument": {"root": {"nodeId": 1}},
            "DOM.getOuterHTML": {"outerHTML": "<title>page</title>"},
        }.get(method, {})

    async def dwell(self, seconds):
        await asyncio.sleep(seconds)

    def audit(self):
        return []


async def test_a_request_finishing_during_body_collection_is_recorded(tmp_path, monkeypatch):
    monkeypatch.setattr(network, "JSONSocket", LateTraffic)
    store = Store(tmp_path, new_run_id())
    budget = Budget(dwell_seconds=0.1)
    await network.capture("", "http://127.0.0.1/", store, ["127.0.0.1"], True, budget, False)
    records = json.loads((store.directory / "network.json").read_text())
    assert {record["request_id"]: bool(record["body"]) for record in records} == {
        "early": True,
        "late": False,
    }
