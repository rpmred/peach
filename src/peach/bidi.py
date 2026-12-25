"""Direct Firefox WebDriver BiDi, not Chromium CDP or legacy Marionette."""

from __future__ import annotations

import asyncio
import base64
import json
import os
import socket
import tempfile
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import urlopen

from .cdp import JSONSocket
from .errors import EngineUnavailable
from .models import navigation_allowed, new_run_id
from .storage import Store

METHODS = frozenset(
    {
        "session.status",
        "browsingContext.create",
        "browsingContext.getTree",
        "browsingContext.navigate",
        "script.evaluate",
        "browsingContext.captureScreenshot",
        "browsingContext.close",
    }
)


def _http_json(port: int):
    with urlopen(f"http://127.0.0.1:{port}/session", timeout=1) as response:
        packet = json.loads(response.read(65_536))
    value = packet.get("value", packet)
    capabilities = value.get("capabilities", value)
    remote = capabilities.get("webSocketUrl")
    if not remote:
        raise EngineUnavailable("Direct BiDi did not expose its webSocketUrl")
    parsed = urlsplit(remote)
    if (
        parsed.hostname not in {"127.0.0.1", "localhost"}
        or parsed.scheme != "ws"
        or parsed.port != port
    ):
        raise EngineUnavailable("Only explicitly selected loopback BiDi endpoints are used")
    return remote


async def endpoint(port: int, timeout_seconds: float = 15):
    if not isinstance(port, int) or not 1 <= port <= 65_535:
        return None
    try:
        async with asyncio.timeout(timeout_seconds):
            while True:
                try:
                    return await asyncio.to_thread(_http_json, port)
                except (OSError, ValueError, KeyError):
                    await asyncio.sleep(0.05)
    except TimeoutError as error:
        raise EngineUnavailable(
            f"Direct Firefox BiDi endpoint timed out after {timeout_seconds}s"
        ) from error


async def run_binary(binary: Path, recipe, target: str):
    if not navigation_allowed(target, recipe.allow_hosts, recipe.allow_local):
        raise EngineUnavailable("Target is not permitted")
    store = Store(Path(recipe.output).resolve(), new_run_id())
    if not binary.is_file() or not os.access(binary, os.X_OK):
        raise EngineUnavailable(f"Firefox executable required: {binary}")
    with tempfile.TemporaryDirectory(prefix="peach-firefox-") as profile:
        with socket.socket() as listener:
            listener.bind(("127.0.0.1", 0))
            port = listener.getsockname()[1]
        process = await asyncio.create_subprocess_exec(
            str(binary),
            "--no-remote",
            "--profile",
            profile,
            "--remote-debugging-port",
            str(port),
            "--headless",
            "about:blank",
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.DEVNULL,
            stderr=asyncio.subprocess.DEVNULL,
            start_new_session=True,
        )
        try:
            address = await endpoint(port, min(15, recipe.budget.command_seconds))
            async with JSONSocket(address, raw_methods(), recipe.budget.command_seconds) as ws_bidi:
                tree = await ws_bidi.call("browsingContext.getTree", {"maxDepth": 0})
                contexts = tree.get("contexts", [])
                if contexts:
                    context = contexts[0]["context"]
                else:
                    context = (await ws_bidi.call("browsingContext.create", {"type": "tab"}))[
                        "context"
                    ]
                await ws_bidi.call(
                    "browsingContext.navigate", {"context": context, "url": target, "wait": "none"}
                )
                await asyncio.sleep(recipe.budget.dwell_seconds)
                outer = await ws_bidi.call(
                    "script.evaluate",
                    {
                        "expression": "document.documentElement.outerHTML",
                        "target": {"context": context},
                        "awaitPromise": False,
                        "resultOwnership": "none",
                    },
                )
                store.bytes("page.html", outer["result"]["value"].encode())
                state = await ws_bidi.call(
                    "script.evaluate",
                    {
                        "expression": "JSON.stringify({title:document.title, webdriver:navigator.webdriver, userAgent:navigator.userAgent})",
                        "target": {"context": context},
                        "awaitPromise": False,
                        "resultOwnership": "none",
                    },
                )
                details = json.loads(state["result"]["value"])
                store.json("page.json", details)
                store.json("network.json", [])
                store.json("cdp-commands.json", [])
                store.json("bidi-commands.json", ws_bidi.audit())
                if recipe.screenshot:
                    photo = base64.b64decode(
                        (
                            await ws_bidi.call(
                                "browsingContext.captureScreenshot", {"context": context}
                            )
                        )["data"],
                        validate=True,
                    )
                    store.bytes("page.png", photo)
                store.json(
                    "engine.json",
                    {
                        "family": "firefox",
                        "browser_executable": str(binary),
                        "webdriver_BiDi": True,
                        "script_evaluate_after_dwell": True,
                    },
                )
        finally:
            import signal

            if process.returncode is None:
                os.killpg(process.pid, signal.SIGTERM)
                try:
                    await asyncio.wait_for(process.wait(), 5)
                except TimeoutError:
                    os.killpg(process.pid, signal.SIGKILL)
                    await process.wait()
    store.finish(
        {
            "mode": "client",
            "status": "captured",
            "target": target,
            "engine": {"family": "firefox", "transport": "webdriver-bidi"},
            "network_observation": "not captured by this BiDi adapter; not equivalent to CDP or VV8",
            "screenshot_requested": recipe.screenshot,
        }
    )
    return str(store.directory)


def raw_methods():
    return METHODS


async def capture_binary(*args):
    return await run_binary(*args)
