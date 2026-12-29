from __future__ import annotations

import asyncio
import base64
from dataclasses import asdict, dataclass, field
from datetime import UTC, datetime
from html.parser import HTMLParser
from urllib.parse import parse_qsl, urlsplit

from . import __version__
from .cdp import BASELINE, JSONSocket
from .errors import CDPError
from .models import Budget, navigation_allowed
from .replay import METHODS as REPLAY_METHODS
from .storage import Store
from .thumbnail import METHODS as THUMBNAIL_METHODS

METHODS = frozenset({"Page.getResourceTree", "Page.getResourceContent"})
# Bodies read from the browser at once.
BODY_READS = 8


class ParsedDocument(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.skip = 0
        self.title = ""
        self.links = []
        self.in_title = False
        self.text_parts = []

    def handle_starttag(self, tag, attrs):
        self.skip += tag in {"script", "style", "template", "noscript"}
        if tag == "title":
            self.in_title = True
        if tag == "a":
            for name, value in attrs:
                if name == "href" and value and not value.startswith(("javascript:", "data:")):
                    self.links.append(value)

    def handle_endtag(self, tag):
        self.skip = max(self.skip - (tag in {"script", "style", "template", "noscript"}), 0)
        if tag == "title":
            self.in_title = False

    def handle_data(self, data):
        if not self.skip:
            self.text_parts.append(data)
        if self.in_title:
            self.title += data


@dataclass(slots=True)
class NetworkRecord:
    request_id: str
    url: str
    resource_type: str
    method: str
    status: int = 0
    mime_type: str = ""
    error: str = ""
    body: dict | None = None
    body_error: str = ""
    body_fallback: bool = False
    frame_id: str = ""
    main_document: bool = False
    finished: bool = False
    request_body: dict | None = None
    request_headers: dict = field(default_factory=dict)
    response_headers: dict = field(default_factory=dict)
    # Cookie names only. Their values identify a session and are never stored.
    cookies_sent: list = field(default_factory=list)
    cookies_set: list = field(default_factory=list)
    # Each hop that answered with a redirect, in order, before the URL above.
    redirects: list = field(default_factory=list)
    # What caused the request, as the browser reports it: the parser at a place in the
    # page, or a script and the line it was running.
    initiator: dict = field(default_factory=dict)
    # When the request started (UTC), how long until its last byte, and what it cost on
    # the wire with headers. None where the browser never reported an end.
    started_at: str = ""
    duration_ms: float | None = None
    transferred_bytes: int | None = None
    protocol: str = ""
    status_text: str = ""
    # Milliseconds spent sending, waiting for the first byte, and receiving.
    timings: dict = field(default_factory=dict)


class Network:
    def __init__(self, budget: Budget, hosts: list[str], local: bool):
        self.budget = budget
        self.hosts = hosts
        self.local = local
        self.requests = {}
        self.on_finished = None
        self.main_frame = None
        self.dropped = 0
        self.early = {}
        self.extra = {}
        self.starts = {}
        self.headers_done = {}
        self.total = 0
        self.warnings = []

    def top_level(self, params) -> bool:
        """Whether a document request navigates the page itself.

        A frame inside the page loading a document from another host is a resource of the
        page, like its scripts and images, and is recorded as one. Until the page's own
        frame is known, every document is treated as the page's.
        """
        frame = params.get("frameId")
        return self.main_frame is None or frame is None or frame == self.main_frame

    def response_meta(self, identity: str, response: dict):
        record = self.requests.get(identity)
        if record:
            record.status = int(response.get("status", 0))
            record.mime_type = response.get("mimeType", "")
            record.protocol = str(response.get("protocol", ""))[:40]
            record.status_text = str(response.get("statusText", ""))[:200]
            self.response_headers(record, response.get("headers"))
            timing = response.get("timing")
            try:
                record.timings = {
                    "send": round(timing["sendEnd"] - timing["sendStart"], 3),
                    "wait": round(timing["receiveHeadersStart"] - timing["sendEnd"], 3),
                }
                self.headers_done[identity] = (
                    timing["requestTime"] + timing["receiveHeadersEnd"] / 1000
                )
            except (TypeError, KeyError):
                record.timings = {}

    def request_headers(self, record, headers):
        kept, names = _headers(headers)
        record.request_headers.update(kept)
        record.cookies_sent = sorted(set(record.cookies_sent) | names)

    def response_headers(self, record, headers):
        kept, names = _headers(headers)
        record.response_headers.update(kept)
        record.cookies_set = sorted(set(record.cookies_set) | names)

    def event(self, message):
        kind = message.get("method")
        params = message.get("params", {})
        identity = params.get("requestId", "")
        if kind == "Network.requestWillBeSent":
            if redirect := params.get("redirectResponse"):
                self.response_meta(identity, redirect)
            request = params.get("request", {})
            url = request.get("url", "")
            if (
                params.get("type") == "Document"
                and self.top_level(params)
                and not navigation_allowed(url, self.hosts, self.local)
            ):
                host = (urlsplit(url).hostname or "")[:200]
                raise CDPError(f"Navigation is outside authorized target hosts: {host}")
            is_new = identity not in self.requests
            if is_new:
                if len(self.requests) >= self.budget.max_requests:
                    # Counted, not kept. The page goes on being captured within its budget;
                    # ending the capture here would throw away everything already recorded.
                    self.dropped += 1
                    return
                self.requests[identity] = NetworkRecord(
                    identity, url, params.get("type", ""), request.get("method", "")
                )
                self.requests[identity].frame_id = params.get("frameId", "")
                self.requests[identity].initiator = _initiator(params.get("initiator"))
                self.starts[identity] = params.get("timestamp")
                try:
                    started = datetime.fromtimestamp(params["wallTime"], UTC)
                    self.requests[identity].started_at = started.isoformat(
                        timespec="milliseconds"
                    ).replace("+00:00", "Z")
                except (KeyError, TypeError, ValueError, OverflowError, OSError):
                    pass
            record = self.requests[identity]
            record.url = url
            if redirect:
                record.redirects.append(
                    {
                        "url": str(redirect.get("url", ""))[:4000],
                        "status": int(redirect.get("status", 0)),
                        "location": record.response_headers.get("location", ""),
                        "cookies_set": record.cookies_set,
                    }
                )
                # A new request under the same id: the headers so far were the last hop's.
                record.request_headers, record.cookies_sent = {}, []
                record.response_headers, record.cookies_set = {}, []
                record.status = 0
            self.request_headers(record, request.get("headers"))
            for early in self.early.pop(identity, []):
                self.event(early)
            post_data = request.get("postData")
            if (
                record.request_body is None
                and request.get("hasPostData")
                and isinstance(post_data, str)
            ):
                encoded = post_data.encode("utf-8")
                if (
                    len(encoded) <= self.budget.max_body_bytes
                    and self.total + len(encoded) <= self.budget.max_total_bytes
                ):
                    record.request_body = {"content": post_data}
                    self.total += len(encoded)
                else:
                    self.warnings.append(
                        {"request_id": identity, "request_body_error": "byte budget exceeded"}
                    )
        elif kind == "Network.responseReceived":
            self.response_meta(identity, params.get("response", {}))
        elif kind in {"Network.requestWillBeSentExtraInfo", "Network.responseReceivedExtraInfo"}:
            # The headers as they went over the wire, cookies included. The browser may
            # send these before it announces the request they belong to.
            record = self.requests.get(identity)
            if record is None:
                if len(self.early) < self.budget.max_requests:
                    self.early.setdefault(identity, []).append(message)
            else:
                # The nth of these belongs to the nth hop. One for a hop that has already
                # been filed as a redirect arrived late.
                seen = self.extra.setdefault((identity, kind), 0)
                self.extra[identity, kind] = seen + 1
                if seen >= len(record.redirects):
                    if kind == "Network.requestWillBeSentExtraInfo":
                        self.request_headers(record, params.get("headers"))
                    else:
                        self.response_headers(record, params.get("headers"))
                elif kind == "Network.responseReceivedExtraInfo":
                    hop = record.redirects[seen]
                    kept, names = _headers(params.get("headers"))
                    hop["cookies_set"] = sorted(set(hop["cookies_set"]) | names)
                    hop["location"] = hop["location"] or kept.get("location", "")
        elif kind == "Network.loadingFailed" and identity in self.requests:
            self.requests[identity].error = params.get("errorText", "")[:300]
            self.ended(identity, params)
        elif kind == "Network.loadingFinished":
            if identity in self.requests:
                self.requests[identity].finished = True
            self.ended(identity, params)
            if self.on_finished:
                self.on_finished(identity)

    def ended(self, identity, params):
        record, at = self.requests.get(identity), params.get("timestamp")
        if record is None or not isinstance(at, int | float):
            return
        if isinstance(self.starts.get(identity), int | float):
            record.duration_ms = round((at - self.starts[identity]) * 1000, 3)
        if identity in self.headers_done and record.timings:
            record.timings["receive"] = round(max(at - self.headers_done[identity], 0) * 1000, 3)
        size = params.get("encodedDataLength")
        if isinstance(size, int | float) and size >= 0:
            record.transferred_bytes = int(size)

    def storage(self, store, bodies, fallback):
        result = []
        for record in self.requests.values():
            if isinstance(record.request_body, dict) and isinstance(
                record.request_body.get("content"), str
            ):
                record.request_body = store.body(
                    record.request_body["content"].encode("utf-8"), "application/json"
                )
            content = bodies.get(record.request_id, fallback.get(record.url))
            if content is not None:
                record.body_fallback = record.request_id not in bodies
                record.body = store.body(content, record.mime_type)
            elif record.resource_type == "Script":
                record.body_error = "script body not available from this browser baseline"
            result.append(asdict(record))
        store.json("network.json", result)
        store.json("capture-warnings.json", self.warnings)
        store.json(
            "har.json",
            {
                "log": {
                    "version": "1.2",
                    "creator": {"name": "peach", "version": __version__},
                    "entries": [_har_entry(record, store) for record in result],
                }
            },
        )


def _initiator(initiator) -> dict:
    if not isinstance(initiator, dict):
        return {}
    url, line = initiator.get("url"), initiator.get("lineNumber")
    stack = initiator.get("stack")
    # For a script the place is the innermost frame; a timer or promise callback has no
    # frames of its own, and the frames that scheduled it are under "parent".
    for _ in range(20):
        if url or not isinstance(stack, dict):
            break
        frames = stack.get("callFrames") or []
        if frames and isinstance(frames[0], dict):
            url, line = frames[0].get("url"), frames[0].get("lineNumber")
        stack = stack.get("parent")
    return {
        "type": str(initiator.get("type", ""))[:40],
        "url": str(url or "")[:4000],
        # The browser counts lines from 0; this is the line as an editor shows it.
        "line": line + 1 if isinstance(line, int) else None,
    }


SECRET_HEADERS = {"authorization", "proxy-authorization"}


def _headers(headers) -> tuple[dict, set]:
    """Headers fit to store, and the names of the cookies they carried.

    Cookie values and credentials are left out: a capture is evidence of what a page
    loaded, and must be safe to keep and to hand on.
    """
    kept, names = {}, set()
    if not isinstance(headers, dict):
        return kept, names
    for name, value in list(headers.items())[:100]:
        lower, value = str(name).lower(), str(value)
        if lower == "cookie":
            names |= {part.split("=", 1)[0].strip() for part in value.split(";") if part.strip()}
        elif lower == "set-cookie":
            # The browser joins several Set-Cookie headers with newlines.
            names |= {line.split("=", 1)[0].strip() for line in value.split("\n") if line.strip()}
        elif lower in SECRET_HEADERS:
            kept[lower] = "[redacted]"
        else:
            kept[lower] = value[:2000]
    return kept, {name[:200] for name in names if name}


def _har_entry(record, store) -> dict:
    """One HAR 1.2 entry. -1 is HAR's way of saying a number was not measured."""

    def pairs(headers):
        return [{"name": name, "value": value} for name, value in headers.items()]

    def cookies(names):
        return [{"name": name, "value": "[not stored]"} for name in names]

    timings = record["timings"]
    request = {
        "method": record["method"],
        "url": record["url"],
        "httpVersion": record["protocol"],
        "cookies": cookies(record["cookies_sent"]),
        "headers": pairs(record["request_headers"]),
        "queryString": [
            {"name": name, "value": value}
            for name, value in parse_qsl(urlsplit(record["url"]).query, keep_blank_values=True)
        ],
        "headersSize": -1,
        "bodySize": (record.get("request_body") or {}).get("bytes", 0),
    }
    content_type = record["request_headers"].get("content-type", "")
    if post := _har_post_data(record.get("request_body"), store, content_type):
        request["postData"] = post
    content = _har_content(record.get("body"))
    content["mimeType"] = record["mime_type"]
    return {
        "startedDateTime": record["started_at"],
        "time": -1 if record["duration_ms"] is None else record["duration_ms"],
        "request": request,
        "response": {
            "status": record["status"],
            "statusText": record["status_text"],
            "httpVersion": record["protocol"],
            "cookies": cookies(record["cookies_set"]),
            "headers": pairs(record["response_headers"]),
            "content": content,
            "redirectURL": record["response_headers"].get("location", ""),
            "headersSize": -1,
            "bodySize": -1,
            "_transferSize": record["transferred_bytes"],
        },
        "cache": {},
        "timings": {name: timings.get(name, -1) for name in ("send", "wait", "receive")},
        "_resourceType": record["resource_type"],
        "_initiator": record["initiator"],
        "_redirects": record["redirects"],
    }


def _har_post_data(artifact, store, content_type=""):
    if not artifact or not artifact.get("path"):
        return None
    try:
        text = (store.directory / artifact["path"]).read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError):
        text = "[sealed binary body artifact]"
    return {"mimeType": content_type, "text": text, "artifact": artifact}


def _har_content(artifact):
    if not artifact or not artifact.get("path"):
        return {"size": 0}
    return {"artifact": artifact, "size": artifact.get("bytes", 0)}


async def capture(
    endpoint: str,
    target: str,
    store: Store,
    hosts: list[str],
    local: bool,
    budget: Budget,
    screenshot: bool,
    *,
    client: bool = False,
    thumbnail=None,
    replay=None,
):
    allowed = BASELINE | METHODS | (frozenset({"Runtime.evaluate"}) if client else frozenset())
    if thumbnail:
        allowed |= THUMBNAIL_METHODS
    if replay:
        allowed |= REPLAY_METHODS
    async with JSONSocket(endpoint, allowed, budget.command_seconds) as socket:
        network = Network(budget, hosts, local)

        answers = set()

        async def answer(paused):
            """Answer one request from the capture being replayed, or refuse it."""
            request = paused.get("request", {})
            found = replay.lookup(request.get("method", "GET"), request.get("url", ""))
            refusal = {"requestId": paused["requestId"], "errorReason": "BlockedByClient"}
            try:
                if found is None:
                    await socket.call("Fetch.failRequest", refusal)
                    return
                status, headers, body = found
                await socket.call(
                    "Fetch.fulfillRequest",
                    {
                        "requestId": paused["requestId"],
                        "responseCode": status,
                        "responseHeaders": headers,
                        "body": base64.b64encode(body).decode(),
                    },
                )
            except CDPError as error:
                network.warnings.append(
                    {"replay": request.get("url", "")[:2000], "error": str(error)[:300]}
                )
                if not socket.closed:
                    try:
                        # Left paused, the request would hold the page up for the whole visit.
                        await socket.call("Fetch.failRequest", refusal)
                    except CDPError:
                        pass

        async def handler(message):
            if thumbnail and message.get("method") == "Page.screencastFrame":
                thumbnail.events.put_nowait(message["params"])
            elif replay and message.get("method") == "Fetch.requestPaused":
                # Not awaited here: this runs in the loop that reads the browser's replies.
                task = asyncio.create_task(answer(message["params"]))
                answers.add(task)
                task.add_done_callback(answers.discard)
            else:
                network.event(message)

        socket.handler = handler
        await socket.call("Page.enable")
        await socket.call(
            "Network.enable",
            {
                "maxTotalBufferSize": budget.max_total_bytes,
                "maxResourceBufferSize": budget.max_body_bytes,
                "maxPostDataSize": min(budget.max_body_bytes, 1_048_576),
            },
        )
        if replay:
            replay.begin()
            # A body goes back to the browser in one request, base64 and all.
            socket.max_request = max(socket.max_request, budget.max_body_bytes * 4 // 3 + 65_536)
            await socket.call("Fetch.enable", {"patterns": [{"urlPattern": "*"}]})
        if thumbnail:
            await thumbnail.attach(socket)
        bodies = {}
        reads = {}
        slots = asyncio.Semaphore(BODY_READS)

        async def read_body(identity):
            try:
                async with slots:
                    result = await socket.call(
                        "Network.getResponseBody",
                        {"requestId": identity},
                        timeout=min(2, budget.command_seconds),
                    )
                text = result.get("body", "")
                data = (
                    base64.b64decode(text, validate=True)
                    if result.get("base64Encoded")
                    else text.encode()
                )
                if (
                    len(data) > budget.max_body_bytes
                    or network.total + len(data) > budget.max_total_bytes
                ):
                    raise CDPError("Response body cap exceeded")
                bodies[identity] = data
                network.total += len(data)
            except (CDPError, ValueError) as error:
                network.warnings.append(
                    {"request_id": identity, "body_error": type(error).__name__}
                )

        def finished(identity):
            # Read each body as its request finishes: the dwell is otherwise idle, and the
            # browser may drop a body from its buffer before the dwell is over.
            # Documents too: page.html is the DOM after scripts ran, and a replay needs
            # the page as the server sent it.
            if identity in network.requests and identity not in reads:
                reads[identity] = asyncio.create_task(read_body(identity))

        network.on_finished = finished
        try:
            navigation = await socket.call("Page.navigate", {"url": target})
            if navigation.get("errorText"):
                raise CDPError(navigation["errorText"])
            network.main_frame = navigation.get("frameId")
            await socket.dwell(budget.dwell_seconds)
            # A request that finishes from here on is recorded, without its body.
            network.on_finished = None
            await asyncio.gather(*reads.values())
        finally:
            for read in reads.values():
                read.cancel()
        held = {network.requests[identity].url for identity in bodies}
        fallback = {}
        tree = await socket.call("Page.getResourceTree")
        frames = []

        def frame_tree(node):
            frames.append(node)
            for child in node.get("childFrames", []):
                frame_tree(child)

        frame_tree(tree["frameTree"])
        for frame in frames:
            for resource in frame.get("resources", []):
                if resource["url"] in held or resource["url"] in fallback:
                    continue
                if (
                    resource.get("contentSize", 0) > budget.max_body_bytes
                    or network.total >= budget.max_total_bytes
                ):
                    network.warnings.append(
                        {"resource": resource["url"], "body_error": "byte budget exceeded"}
                    )
                    continue
                try:
                    item = await socket.call(
                        "Page.getResourceContent",
                        {"frameId": frame["frame"]["id"], "url": resource["url"]},
                    )
                    content = (
                        base64.b64decode(item["content"])
                        if item.get("base64Encoded")
                        else item.get("content", "").encode()
                    )
                    if (
                        len(content) > budget.max_body_bytes
                        or network.total + len(content) > budget.max_total_bytes
                    ):
                        raise CDPError("Script resource body exceeds limit")
                    fallback[resource["url"]] = content
                    network.total += len(content)
                except (CDPError, ValueError) as error:
                    network.warnings.append(
                        {"resource": resource["url"], "body_error": type(error).__name__}
                    )
        root = await socket.call("DOM.getDocument", {"depth": 1})
        html = (await socket.call("DOM.getOuterHTML", {"nodeId": root["root"]["nodeId"]})).get(
            "outerHTML", ""
        )
        if len(html.encode()) > budget.max_body_bytes:
            raise CDPError("Final DOM exceeds byte limit")
        store.bytes("page.html", html.encode())
        document = ParsedDocument()
        document.feed(html)
        page = {
            "title": document.title,
            "text": " ".join(" ".join(document.text_parts).split()),
            "links": document.links[:10000],
            "webdriver": None,
        }
        if client:
            answer = await socket.call(
                "Runtime.evaluate", {"expression": "navigator.webdriver", "returnByValue": True}
            )
            page["webdriver"] = answer.get("result", {}).get("value")
        if screenshot:
            try:
                raw_frame = await socket.call("Page.captureScreenshot", {"format": "png"})
                photo = base64.b64decode(raw_frame["data"], validate=True)
                store.bytes("page.png", photo)
            except (CDPError, ValueError) as error:
                network.warnings.append(
                    {"artifact": "page.png", "screenshot_error": type(error).__name__}
                )
        main_frame = tree["frameTree"]["frame"]["id"]
        for item in network.requests.values():
            item.main_document = item.resource_type == "Document" and item.frame_id == main_frame
        if network.dropped:
            network.warnings.append(
                {"requests_not_recorded": network.dropped, "limit": budget.max_requests}
            )
        network.storage(store, bodies, fallback)
        store.json("page.json", page)
        store.json("cdp-commands.json", socket.audit())
        for task in list(answers):
            task.cancel()
        result = {
            "network_requests": len(network.requests),
            "blocked": any(
                item.main_document and item.status in {401, 403, 429}
                for item in network.requests.values()
            ),
            "body_bytes": network.total,
            "body_capture_warnings": len(network.warnings),
            "requests_not_recorded": network.dropped,
        }
        if replay:
            result["replay"] = replay.summary()
        return result
