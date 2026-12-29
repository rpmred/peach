"""Chrome Native Messaging bridge. No listener, arbitrary commands or file access API."""

from __future__ import annotations

import asyncio
import json
import re
import shlex
import sqlite3
import struct
import sys
from pathlib import Path

from .analysis import vendor_names
from .errors import PeachError
from .intelligence import DIGEST, SIGNALS, classify, read_list, remember
from .reader import read_page

NAME = "org.peach.companion"
LIMIT = 262144


def home():
    return Path.home() / ".local/share/peach"


def _extension_dir():
    desktop = Path(__file__).resolve().parents[3] / "peach-desktop" / "extension"
    if (desktop / "manifest.json").is_file():
        return desktop
    return Path(__file__).resolve().parent / "extension"


def install(extension_id=None):
    extension = _extension_dir()
    directory = home()
    info = {"load_unpacked": str(extension), "data": str(directory)}
    if not extension_id:
        info["next"] = "Load this folder in Chrome, then run peach companion EXTENSION_ID"
        return info
    if not re.fullmatch("[a-p]{32}", extension_id):
        raise ValueError("Copy the 32-letter Peach ID from chrome://extensions")
    origin = f"chrome-extension://{extension_id}/"
    base = (
        "Library/Application Support/Google/Chrome"
        if sys.platform == "darwin"
        else ".config/google-chrome"
    )
    hosts = Path.home() / base / "NativeMessagingHosts"
    hosts.mkdir(parents=True, exist_ok=True)
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    host = directory / "companion"
    launcher = directory / "companion.new"
    with launcher.open("x") as stream:
        stream.write(
            f'#!/bin/sh\nexec {shlex.quote(sys.executable)} -Im peach.companion {origin} "$@"\n'
        )
    launcher.chmod(0o700)
    launcher.replace(host)
    manifest = hosts / f"{NAME}.json"
    descriptor = dict(
        name=NAME,
        description="Peach local companion",
        type="stdio",
        path=str(host),
        allowed_origins=[origin],
    )
    temporary = manifest.with_suffix(".new")
    with temporary.open("x") as stream:
        json.dump(descriptor, stream)
    temporary.replace(manifest)
    return {**info, "registered": str(manifest), "extension": extension_id}


def inspect(message, directory):
    scripts = message.get("scripts")
    if not isinstance(scripts, list) or len(scripts) > 128:
        raise ValueError("Invalid snapshot")
    denied = read_list(directory / "malicious.sha256")
    rows = []
    for script in scripts:
        if not isinstance(script, dict):
            raise ValueError("Invalid script")
        digest = script.get("sha256")
        signals = script.get("indicators", [])
        url = script.get("url", "")
        if (
            not isinstance(url, str)
            or len(url) > 1024
            or (digest is not None and not DIGEST.fullmatch(digest))
            or not isinstance(signals, list)
            or len(signals) > len(SIGNALS)
            or any(name not in SIGNALS for name in signals)
        ):
            raise ValueError("Invalid metadata")
        label, reason = classify(digest, signals, denied)
        rows.append(
            dict(sha256=digest, classification=label, reason=reason, products=vendor_names(url))
        )
    if message.get("remember") is True:
        remember(directory, rows)
    return {"status": "inspected", "scripts": rows}


async def receive(reader):
    (size,) = struct.unpack("=I", await reader.readexactly(4))
    if not 0 < size <= LIMIT:
        raise ValueError("Invalid frame")
    message = json.loads((await reader.readexactly(size)).decode("utf-8"))
    if not isinstance(message, dict):
        raise ValueError("Invalid message")
    return message


def send(message):
    data = json.dumps(message).encode()
    sys.stdout.buffer.write(struct.pack("=I", len(data)) + data)
    sys.stdout.buffer.flush()


async def serve(reader, emit, directory):
    """One reader per panel. Stop and disconnect both tear down its browser."""
    job = None

    async def work(url):
        try:
            emit(await read_page(url))
        except (PeachError, ValueError, OSError, TimeoutError, KeyError):
            emit({"status": "unavailable"})

    async def stop():
        if job is not None:
            if not job.done():
                job.cancel()
            await asyncio.gather(job, return_exceptions=True)

    try:
        while True:
            message = await receive(reader)
            action = message.get("action")
            if action == "stop":
                await stop()
                job = None
                emit({"status": "stopped"})
            elif action == "read" and message.get("authorized") is True:
                if job and not job.done():
                    emit({"status": "busy"})
                else:
                    job = asyncio.create_task(work(message.get("url")))
            elif action == "inspect":
                emit({**inspect(message, directory), "id": message.get("id")})
            elif action == "forget":
                remember(directory, [], clear=True)
                emit({"status": "cleared"})
            else:
                raise ValueError("Invalid action")
    except asyncio.IncompleteReadError:
        pass
    finally:
        await stop()


async def connect():
    reader = asyncio.StreamReader()
    loop = asyncio.get_running_loop()
    transport, _ = await loop.connect_read_pipe(
        lambda: asyncio.StreamReaderProtocol(reader), sys.stdin.buffer
    )
    try:
        await serve(reader, send, home())
    finally:
        transport.close()


def main():
    from .cli import Interrupted, run

    if (
        len(sys.argv) < 3
        or sys.argv[1] != sys.argv[2]
        or not re.fullmatch("chrome-extension://[a-p]{32}/", sys.argv[1])
    ):
        return 2
    try:
        run(connect())
    except (Interrupted, PeachError, OSError, TypeError, ValueError, RecursionError, sqlite3.Error):
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
