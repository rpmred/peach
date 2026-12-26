from __future__ import annotations

import asyncio
import json
import os
import signal
import tempfile
from pathlib import Path
from urllib.parse import urlsplit

import websockets

from .errors import CDPError, EngineUnavailable

BASELINE = frozenset(
    {
        "Page.enable",
        "Network.enable",
        "Network.setCacheDisabled",
        "Page.navigate",
        "Network.getResponseBody",
        "DOM.getDocument",
        "DOM.getOuterHTML",
        "Page.captureScreenshot",
    }
)
CLIENT = BASELINE | {"Runtime.evaluate"}
FORBIDDEN = {
    "Runtime.enable",
    "Debugger.enable",
    "Runtime.evaluate",
    "Page.addScriptToEvaluateOnNewDocument",
}


class JSONSocket:
    def __init__(self, endpoint: str, allowed: frozenset[str], timeout: float = 20):
        parts = urlsplit(endpoint)
        if parts.scheme not in {"ws", "wss"} or parts.hostname not in {"127.0.0.1", "localhost"}:
            raise CDPError("Only explicit localhost browser sockets are supported")
        self.endpoint = endpoint
        self.timeout = timeout
        self.allowed = allowed
        self.socket = None
        self.receiver = None
        self.outbound = asyncio.Lock()
        self.responses = {}
        self.serial = 0
        self.handler = None
        self.commands = []
        self.closed = False
        self.failure = None
        self.ended = asyncio.Event()
        self.max_request = 1_048_576

    async def __aenter__(self):
        try:
            self.socket = await websockets.connect(
                self.endpoint,
                max_size=67_108_864,
                origin="http://localhost",
                open_timeout=10,
                close_timeout=2,
            )
        except Exception as error:
            raise CDPError(
                f"Could not attach to the chosen local browser: {type(error).__name__}"
            ) from error
        self.receiver = asyncio.create_task(self.read_loop())
        self.wrapper = None
        return self

    async def __aexit__(self, error_type, error, traceback):
        self.closed = True
        if self.socket:
            try:
                await asyncio.wait_for(self.socket.close(), 2)
            except (TimeoutError, OSError):
                pass
        if self.receiver:
            self.receiver.cancel()
            await asyncio.gather(self.receiver, return_exceptions=True)
            self.receiver = None
        self.socket = None

    async def call(
        self, method: str, params: dict | None = None, timeout: float | None = None
    ) -> dict:
        if method not in self.allowed:
            raise CDPError(f"Method forbidden by selected baseline: {method}")
        if self.socket is None or self.closed:
            raise self._lost()
        self.serial += 1
        identity = self.serial
        future = asyncio.get_running_loop().create_future()
        self.responses[identity] = future
        packet = {"id": identity, "method": method, "params": params or {}}
        timeout = self.timeout if timeout is None else timeout
        entry = {"method": method, "sequence": identity, "success": False}
        self.commands.append(entry)
        try:
            data = json.dumps(packet, separators=(",", ":"))
            if len(data) > self.max_request:
                raise CDPError(f"Protocol request exceeds {self.max_request} bytes")
            async with asyncio.timeout(timeout):
                async with self.outbound:
                    await self.socket.send(data)
                result = await future
            if not isinstance(result, dict) or "result" not in result:
                raise CDPError("Malformed browser response")
            entry["success"] = True
            return result["result"]
        except TimeoutError as error:
            entry["error"] = "timeout"
            raise CDPError(f"Browser command timed out: {method}") from error
        except (websockets.ConnectionClosed, OSError) as error:
            entry["error"] = "connection closed"
            raise CDPError(f"Browser connection closed during {method}") from error
        except CDPError as error:
            entry["error"] = str(error)[:500]
            raise
        finally:
            self.responses.pop(identity, None)

    async def read_loop(self):
        failure = None
        try:
            async for incoming in self.socket:
                message = json.loads(incoming)
                identity = message.get("id") if isinstance(message, dict) else None
                if identity is not None:
                    future = self.responses.get(identity)
                    if not future or future.done():
                        continue
                    if "error" in message:
                        future.set_exception(CDPError(str(message["error"])[:400]))
                    else:
                        future.set_result(message)
                elif self.handler:
                    await self.handler(message)
        except (websockets.ConnectionClosed, OSError):
            pass
        except CDPError as error:
            failure = error
        except Exception as error:
            failure = CDPError(
                f"Browser collection failed: {type(error).__name__}: {str(error)[:300]}"
            )
        # Kept so that whoever asks next is told why, not only that the socket is closed.
        self.failure = failure or CDPError("Browser connection closed")
        for future in self.responses.values():
            if not future.done():
                future.set_exception(self._lost())
        self.closed = True
        self.ended.set()

    def _lost(self) -> CDPError:
        return CDPError(str(self.failure)) if self.failure else CDPError("Socket closed")

    async def dwell(self, seconds: float) -> None:
        """Wait out the dwell, or stop at once if the browser connection is lost."""
        try:
            async with asyncio.timeout(seconds):
                await self.ended.wait()
        except TimeoutError:
            return
        raise self._lost()

    def audit(self) -> list[dict]:
        if self.allowed == BASELINE:
            assert all(item["method"] not in FORBIDDEN for item in self.commands)
        return self.commands


class BrowserProcess:
    def __init__(
        self,
        executable: Path,
        profile: Path,
        port: int,
        *,
        headed: bool = False,
        native: bool = False,
    ):
        path = executable.expanduser().resolve()
        if not path.is_file():
            raise EngineUnavailable(f"No browser executable: {path}")
        if not os.access(path, os.X_OK):
            raise EngineUnavailable("The chosen executable lacks execute permission")
        if path.name.lower().startswith("firefox"):
            raise CDPError("Use the Firefox BiDi adapter, not the Chromium CDP adapter")
        self.arguments = [
            str(path),
            "--remote-debugging-address=127.0.0.1",
            f"--remote-debugging-port={port}",
            f"--user-data-dir={profile}",
            "--no-first-run",
            "--no-default-browser-check",
            "--disable-dev-shm-usage",
            "--window-size=1920,1080",
            "--remote-allow-origins=http://localhost",
            "--no-service-autorun",
            "about:blank",
        ]
        self.profile = profile
        self.port = port
        if not headed:
            self.arguments.append("--headless=new")
        if native:
            self.arguments.append("--no-sandbox")
        self.process = None
        self.log = None

    async def start(self):
        try:
            # Appending keeps the browser's writes in order while this side reads the end.
            self.log = tempfile.TemporaryFile(mode="a+b")
        except OSError:
            self.log = None  # Nowhere to write it: start anyway, without an exit reason.
        self.process = await asyncio.create_subprocess_exec(
            *self.arguments,
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.DEVNULL,
            stderr=self.log or asyncio.subprocess.DEVNULL,
            start_new_session=True,
        )

    def exit_reason(self) -> str:
        """The last line the browser wrote to stderr."""
        if self.log is None:
            return ""
        try:
            self.log.seek(max(0, self.log.seek(0, 2) - 4096))
            lines = self.log.read().decode(errors="replace").strip().splitlines()
        except (OSError, ValueError):
            return ""
        return lines[-1][:300] if lines else ""

    async def close(self):
        if self.process:
            process, self.process = self.process, None
            await stop(process)
        if self.log is not None:
            self.log.close()
            self.log = None


def _signal_group(pid: int, number: int) -> None:
    try:
        os.killpg(pid, number)
    except (ProcessLookupError, PermissionError):
        pass  # The group has already gone.


async def stop(process) -> None:
    """Terminate a browser started in its own session, and whatever it left running."""
    try:
        if process.returncode is None:
            _signal_group(process.pid, signal.SIGTERM)
            await asyncio.wait_for(process.wait(), 5)
    except TimeoutError:
        pass
    finally:
        # Also on cancellation. Helpers can outlive the browser, and would go on writing
        # to the profile while it is being removed.
        _signal_group(process.pid, signal.SIGKILL)
    await process.wait()


def discovery(port: int) -> str:
    import urllib.request

    with urllib.request.urlopen(f"http://127.0.0.1:{port}/json/list", timeout=1) as response:
        targets = json.loads(response.read(65_536))
    for target in targets:
        if target.get("type") == "page":
            endpoint = urlsplit(target["webSocketDebuggerUrl"])
            if endpoint.hostname == "127.0.0.1" and endpoint.port == port:
                return target["webSocketDebuggerUrl"]
    raise CDPError("No browser page target")


def version(port: int) -> dict:
    """What the browser says it is, from its own /json/version. No protocol command."""
    import urllib.request

    with urllib.request.urlopen(f"http://127.0.0.1:{port}/json/version", timeout=2) as response:
        answer = json.loads(response.read(65_536))
    names = {
        "browser_version": "Browser",
        "user_agent": "User-Agent",
        "v8_version": "V8-Version",
        "protocol_version": "Protocol-Version",
    }
    return {key: str(answer.get(name, ""))[:400] for key, name in names.items()}


def chosen_port(profile: Path) -> int:
    """The port a browser started with port 0 bound, as it wrote it to its profile."""
    lines = (profile / "DevToolsActivePort").read_text().splitlines()
    if len(lines) < 2:
        raise ValueError("DevToolsActivePort is not complete yet")
    return int(lines[0])


async def wait_discovery(port: int, process: BrowserProcess, timeout: float = 10) -> str:
    """Wait for the page socket. Port 0 means the browser chose its own port."""
    deadline = asyncio.get_running_loop().time() + timeout
    while asyncio.get_running_loop().time() < deadline:
        # Any exit counts, a clean one too: a browser that has gone cannot become ready.
        if process.process and process.process.returncode is not None:
            reason = process.exit_reason()
            raise CDPError(
                f"Browser exited with status {process.process.returncode} before its "
                f"protocol was ready{': ' + reason if reason else ''}"
            )
        try:
            if not port:
                port = process.port = chosen_port(process.profile)
            return await asyncio.to_thread(discovery, port)
        except (OSError, ValueError, TimeoutError, CDPError):
            await asyncio.sleep(0.1 if port else 0.02)
    raise CDPError("Browser did not expose loopback protocol before readiness deadline")
