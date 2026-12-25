"""Direct WebDriver BiDi browser launch and command sequencing for Firefox."""
from __future__ import annotations

import asyncio
import base64
import json
import os
import socket
import tempfile
from pathlib import Path
from urllib.request import urlopen

from .cdp import JSONSocket
from .errors import EngineUnavailable
from .models import new_run_id
from .storage import Store

METHODS = frozenset({
    "session.new", "session.status", "browsingContext.create", "browsingContext.getTree",
    "browsingContext.navigate", "script.evaluate", "browsingContext.captureScreenshot",
})


async def endpoint(port: int, timeout: float = 15):
    deadline = asyncio.get_running_loop().time() + timeout
    while asyncio.get_running_loop().time() < deadline:
        try:
            def request():
                with urlopen(f"http://127.0.0.1:{port}/session", timeout=1) as response:
                    return json.loads(response.read(65_536))
            data = await asyncio.to_thread(request)
            value = data.get("value", data)
            caps = value.get("capabilities", value)
            url = caps.get("webSocketUrl")
            if url:
                return url
        except (OSError, TimeoutError, KeyError, ValueError, json.JSONDecodeError):
            pass
        await asyncio.sleep(.1)
    raise EngineUnavailable("Firefox direct WebDriver BiDi /session endpoint unavailable; no Marionette/Selenium fallback")


class NativeFirefox:
    def __init__(self, executable: Path):
        if not executable.is_file() or not os.access(executable, os.X_OK):
            raise EngineUnavailable(f"Firefox executable required: {executable}")
        self.executable = executable
        self.process = None

    async def launch(self, profile: Path, port: int):
        self.process = await asyncio.create_subprocess_exec(
            str(self.executable), "--no-remote", "--profile", str(profile),
            "--remote-debugging-port", str(port), "--headless", "about:blank",
            stdin=asyncio.subprocess.DEVNULL, stdout=asyncio.subprocess.DEVNULL,
            stderr=asyncio.subprocess.DEVNULL, start_new_session=True,
        )
        return endpoint(port)

    async def stop(self):
        if self.process and self.process.returncode is None:
            self.process.terminate()
            try:
                await asyncio.wait_for(self.process.wait(), 5)
            except TimeoutError:
                self.process.kill()
                await self.process.wait()


async def capture_binary(binary: Path, recipe, target: str):
    store = Store(Path(recipe.output).resolve(), new_run_id())
    firefox = NativeFirefox(binary)
    with tempfile.TemporaryDirectory(dir=tmp_dir()) as profile:
        with socket.socket() as listener:
            listener.bind(("127.0.0.1", 0))
            port = listener.getsockname()[1]
        address = await firefox.launch(Path(profile), port)
        async with JSONSocket(address, METHODS, recipe.budget.command_seconds) as ws:
            await ws.call("session.new", {"capabilities": {"alwaysMatch": {"webSocketUrl": True}}})
            created = await ws.call("browsingContext.create", {"type": "tab", "background": False})
            session_context = created["context"]
            await ws.call("browsingContext.navigate", {"context": session_context, "url": target, "wait": "none"})
            await asyncio.sleep(recipe.budget.dwell_seconds)
            outer = await ws.call("script.evaluate", {"expression": "document.documentElement.outerHTML", "target": {"context": session_context}, "awaitPromise": False, "resultOwnership": "none"})
            html = outer["result"]["value"]
            store.bytes("page.html", html.encode())
            state = await ws.call("script.evaluate", {"expression": "JSON.stringify({title:document.title,webdriver:navigator.webdriver})", "target": {"context": session_context}, "awaitPromise": False, "resultOwnership": "none"})
            state_code = json.loads(state["result"]["value"])
            store.json("page.json", state_code)
            store.json("network.json", [])
            store.json("cdp-commands.json", [])
            store.json("bidi-statement-manifest.json", {"commands": ws.commands, "direct_bidi": True, "legacy_marionette": False, "selenium": False, "engine_family": "firefox"})
            store.json("engine.json", {"family": "firefox", "webdriver_biDi_transport": True, "post_dwell_script_evaluation": True})
        await firefox.stop()
    store.finish({"mode": "client", "status": "captured", "target": target, "engine": {"family": "firefox"}, "body_collection": "BiDi network not acquired", "never_native_vv8": True})
    return str(store.directory)


async def run_firefox(recipe):
    result = []
    for target in recipe.visits or [recipe.target]:
        result.append(await capture_binary(Path(recipe.browser_executable).resolve(), recipe, target))
    return {"captures": result, "count": len(result), "family": "firefox"}


def tmp_dir():
    return None
