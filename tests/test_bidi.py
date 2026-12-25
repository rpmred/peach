from pathlib import Path

import pytest


@pytest.mark.asyncio
async def test_bidi_client_protocol():
    import json

    import websockets

    from peach.bidi import METHODS
    from peach.cdp import JSONSocket

    answers = []

    async def handler(socket):
        for method in ["browsingContext.getTree", "browsingContext.navigate", "script.evaluate"]:
            request = json.loads(await socket.recv())
            assert request["method"] == method
            answers.append(method)
            if method == "browsingContext.getTree":
                result = {"contexts": [{"context": "lab"}]}
            elif method == "browsingContext.navigate":
                result = {"navigation": "nav", "url": "http://localhost/"}
            else:
                result = {"result": {"type": "string", "value": "title"}}
            await socket.send(json.dumps({"id": request["id"], "result": result}))

    async with websockets.serve(handler, "127.0.0.1", 0) as service:
        port = service.sockets[0].getsockname()[1]
        async with JSONSocket(f"ws://127.0.0.1:{port}/session", METHODS, 5) as client:
            tree = await client.call("browsingContext.getTree", {})
            assert tree["contexts"][0]["context"] == "lab"
            await client.call(
                "browsingContext.navigate",
                {"context": "lab", "url": "http://localhost/", "wait": "none"},
            )
            answer = await client.call(
                "script.evaluate",
                {"expression": "navigator.webdriver", "target": {"context": "lab"}},
            )
            assert answer["result"]["value"] == "title"
    assert answers == ["browsingContext.getTree", "browsingContext.navigate", "script.evaluate"]


def test_no_other_browser_driver_dependency():
    package = Path(__file__).parents[1] / "pyproject.toml"
    assert "Selenium" not in package.read_text()
    assert "Puppeteer" not in package.read_text()
