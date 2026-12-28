"""One user-requested background document, in a disposable Chromium profile."""

from __future__ import annotations

import asyncio
import ipaddress
import re
import socket
from html.parser import HTMLParser
from pathlib import Path
from types import SimpleNamespace
from urllib.parse import urlsplit

from .cdp import BrowserProcess, JSONSocket, wait_discovery
from .client import chromium_executable
from .errors import CDPError, ConfigurationError, EngineUnavailable
from .models import host_name, local_host
from .storage import scratch

DENIALS = {401, 403, 429}

METHODS = frozenset(
    {
        "Page.enable",
        "Page.navigate",
        "Network.enable",
        "Page.setDownloadBehavior",
        "Emulation.setScriptExecutionDisabled",
        "Fetch.enable",
        "Fetch.continueRequest",
        "Fetch.failRequest",
        "DOM.getDocument",
        "DOM.getOuterHTML",
    }
)


async def validate_target(url):
    if (
        not isinstance(url, str)
        or len(url) > 2048
        or not url.isascii()
        or any(c in url for c in "?#\\")
        or any(ord(c) <= 32 for c in url)
    ):
        raise ConfigurationError("Use a public HTTPS address without query or fragment")
    host = host_name(url)
    parts = urlsplit(url)
    if (
        parts.scheme != "https"
        or parts.port not in (443, None)
        or "@" in parts.netloc
        or "%" in parts.netloc
        or not re.fullmatch(r"[a-z0-9.-]+", host)
        or local_host(host)
        or "." not in host
    ):
        raise ConfigurationError("Only public HTTPS addresses are supported")
    answers = await asyncio.get_running_loop().getaddrinfo(host, 443, type=socket.SOCK_STREAM)
    addresses = [ipaddress.ip_address(answer[4][0]) for answer in answers]
    if not addresses or any(not ip.is_global or ip.is_multicast for ip in addresses):
        raise ConfigurationError("Private destinations are unavailable")
    return host, str(addresses[0])


class Outline(HTMLParser):
    def __init__(self):
        super().__init__()
        self.tag = ""
        self.title = ""
        self.parts = []
        self.headings = []
        self.preview = ""

    def handle_starttag(self, tag, attrs):
        if tag in {"title", "h1", "h2", "h3", "p"}:
            self.tag, self.parts = tag, []

    def handle_data(self, data):
        if self.tag and len(self.parts) < 100:
            self.parts.append(data[:600])

    def handle_endtag(self, tag):
        if self.tag != tag:
            return
        self.tag = ""
        text = " ".join("".join(self.parts).split())
        if not text:
            return
        if tag == "title":
            self.title = text[:160]
        elif tag == "p":
            self.preview = (self.preview + " " + text).strip()[:600]
        elif len(self.headings) < 12:
            self.headings.append(text[:120])


async def read_document(endpoint, url):
    """Only continue the first matching GET. No redirects, subresources or scripts."""
    queue = asyncio.Queue(maxsize=256)
    finished = asyncio.Event()
    status = 0

    async def events(message):
        nonlocal status
        method = message.get("method")
        params = message.get("params", {})
        if method == "Fetch.requestPaused":
            queue.put_nowait(params)
        elif method == "Network.responseReceived" and params.get("type") == "Document":
            if params["response"]["url"] == url:
                status = params["response"]["status"]
                # A refusal is final as soon as the document headers arrive.
                # Its body can stall or the browser can abandon the navigation.
                if status in DENIALS:
                    finished.set()
        elif method == "Page.loadEventFired" and status:
            finished.set()

    async with JSONSocket(endpoint, METHODS, 12) as channel:

        async def route():
            permitted = True
            while True:
                event = await queue.get()
                request = event["request"]
                args = {"requestId": event["requestId"]}
                if (
                    permitted
                    and request["method"] == "GET"
                    and request["url"] == url
                    and event["resourceType"] == "Document"
                ):
                    permitted = False
                    await channel.call("Fetch.continueRequest", args)
                else:
                    await channel.call(
                        "Fetch.failRequest", {**args, "errorReason": "BlockedByClient"}
                    )

        channel.handler = events
        await channel.call("Page.enable")
        await channel.call("Network.enable")
        await channel.call("Page.setDownloadBehavior", {"behavior": "deny"})
        await channel.call("Emulation.setScriptExecutionDisabled", {"value": True})
        await channel.call("Fetch.enable", {"patterns": [{"urlPattern": "*"}]})
        router = asyncio.create_task(route())
        try:
            try:
                visit = await channel.call("Page.navigate", {"url": url})
                if visit.get("errorText") or visit.get("isDownload"):
                    raise CDPError("Page unavailable or redirected")
                await asyncio.wait_for(finished.wait(), 10)
            except (CDPError, TimeoutError):
                if status not in DENIALS:
                    raise
            if status in DENIALS:
                return {"status": "blocked", "code": status}
            if status != 200:
                return {"status": "unavailable", "code": status}
            doc = await channel.call("DOM.getDocument", {"depth": 0})
            data = await channel.call("DOM.getOuterHTML", {"nodeId": doc["root"]["nodeId"]})
            if len(data["outerHTML"]) > 2_000_000:
                raise CDPError("Background page exceeds the reader limit")
            outline = Outline()
            outline.feed(data["outerHTML"])
            return dict(
                status="ready",
                title=outline.title,
                headings=outline.headings,
                preview=outline.preview,
            )
        finally:
            router.cancel()
            await asyncio.gather(router, return_exceptions=True)


async def read_page(url):
    async with asyncio.timeout(45):
        host, address = await validate_target(url)
        binary = chromium_executable(SimpleNamespace(browser_executable=""))
        if binary is None:
            raise EngineUnavailable("Chrome is unavailable")
        with scratch("peach-read-") as directory:
            browser = BrowserProcess(binary, Path(directory), 0)
            destination = f"[{address}]" if ":" in address else address
            browser.arguments.append(
                f"--host-resolver-rules=MAP {host} {destination}, MAP * ~NOTFOUND"
            )
            try:
                # Stop can arrive while the OS is still creating the process. Finish
                # acquiring its handle so the finally block can reap it in that case.
                launch = asyncio.create_task(browser.start())
                try:
                    await asyncio.shield(launch)
                except asyncio.CancelledError:
                    await launch
                    raise
                endpoint = await wait_discovery(0, browser, 25)
                return await read_document(endpoint, url)
            finally:
                await browser.close()
