"""Direct Firefox WebDriver BiDi, not Chromium CDP or legacy Marionette."""

from __future__ import annotations

import asyncio
import base64
import json
import os
import socket
import tempfile
from pathlib import Path

from .cdp import JSONSocket, stop
from .errors import EngineUnavailable
from .models import navigation_allowed, new_run_id
from .storage import Store, scratch

METHODS = frozenset(
    {
        "session.status",
        "session.new",
        "browsingContext.create",
        "browsingContext.getTree",
        "browsingContext.navigate",
        "script.evaluate",
        "browsingContext.captureScreenshot",
        "browsingContext.close",
    }
)


def _listening(port: int) -> str:
    """The session socket's address, once Firefox is accepting connections on it.

    Firefox serves WebDriver BiDi on the debugging port itself, at /session. There is
    no HTTP document to ask first.
    """
    with socket.create_connection(("127.0.0.1", port), timeout=1):
        return f"ws://127.0.0.1:{port}/session"


async def endpoint(port: int, timeout_seconds: float = 15, process=None, log=None):
    if not isinstance(port, int) or not 1 <= port <= 65_535:
        return None
    try:
        async with asyncio.timeout(timeout_seconds):
            while True:
                if process is not None and process.returncode is not None:
                    raise EngineUnavailable(
                        f"Firefox exited with status {process.returncode} before its "
                        f"protocol was ready{_last_line(log)}"
                    )
                try:
                    return await asyncio.to_thread(_listening, port)
                except OSError:
                    await asyncio.sleep(0.05)
    except TimeoutError as error:
        raise EngineUnavailable(
            f"Direct Firefox BiDi endpoint timed out after {timeout_seconds}s{_last_line(log)}"
        ) from error


def _last_line(log) -> str:
    """What Firefox last wrote to stderr, to say why it is not answering."""
    if log is None:
        return ""
    try:
        log.seek(max(0, log.seek(0, 2) - 4096))
        lines = log.read().decode(errors="replace").strip().splitlines()
    except (OSError, ValueError):
        return ""
    return f": {lines[-1][:300]}" if lines else ""


async def run_binary(binary: Path, recipe, target: str):
    if not navigation_allowed(target, recipe.allow_hosts, recipe.allow_local):
        raise EngineUnavailable("Target is not permitted")
    if not binary.is_file() or not os.access(binary, os.X_OK):
        raise EngineUnavailable(f"Firefox executable required: {binary}")
    store = Store(Path(recipe.output).resolve(), new_run_id())
    with store.failing_as({"mode": "client", "target": target, "engine": {"family": "firefox"}}):
        return await _visit(binary, recipe, target, store)


async def _visit(binary: Path, recipe, target: str, store: Store):
    with scratch("peach-firefox-") as profile:
        with socket.socket() as listener:
            listener.bind(("127.0.0.1", 0))
            port = listener.getsockname()[1]
        log = tempfile.TemporaryFile(mode="a+b")
        process = await asyncio.create_subprocess_exec(
            str(binary),
            "--no-remote",
            "--profile",
            profile,
            "--remote-debugging-port",
            str(port),
            # Firefox refuses a socket whose Origin it was not told to expect.
            "--remote-allow-origins",
            "http://localhost",
            "--headless",
            "about:blank",
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.DEVNULL,
            stderr=log,
            start_new_session=True,
        )
        try:
            # A first start builds the profile, which takes far longer than a command.
            address = await endpoint(port, 60, process, log)
            async with JSONSocket(address, raw_methods(), recipe.budget.command_seconds) as ws_bidi:
                # Nothing else is answered until a session exists.
                await ws_bidi.call("session.new", {"capabilities": {}})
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
            await stop(process)
            log.close()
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
