"""A loopback WebSocket that plays the browser's side of the protocol for tests."""

import json

import websockets

PAGE = {
    "Page.getResourceTree": {"frameTree": {"frame": {"id": "main"}}},
    "DOM.getDocument": {"root": {"nodeId": 1}},
    "DOM.getOuterHTML": {"outerHTML": "<title>page</title>"},
}


class Raw(dict):
    """A reply sent as given, without wrapping it as a result."""


class FakeBrowser:
    """Answers each command with respond(request, emit); None leaves it unanswered."""

    def __init__(self, respond=None):
        self.respond = respond
        self.requests = []

    async def __aenter__(self):
        self.server = await websockets.serve(self._serve, "127.0.0.1", 0)
        port = self.server.sockets[0].getsockname()[1]
        self.endpoint = f"ws://127.0.0.1:{port}/devtools/page/fake"
        return self

    async def __aexit__(self, *_):
        self.server.close()
        await self.server.wait_closed()

    async def _serve(self, socket):
        async def emit(method, params):
            await socket.send(json.dumps({"method": method, "params": params}))

        async for raw in socket:
            request = json.loads(raw)
            self.requests.append(request)
            if self.respond:
                result = await self.respond(request, emit)
            else:
                result = PAGE.get(request["method"], {})
            if isinstance(result, Raw):
                await socket.send(json.dumps({"id": request["id"], **result}))
            elif result is not None:
                await socket.send(json.dumps({"id": request["id"], "result": result}))
