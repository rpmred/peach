from __future__ import annotations

import asyncio
import base64
from dataclasses import asdict, dataclass
from html.parser import HTMLParser

from . import __version__
from .cdp import BASELINE, JSONSocket
from .errors import CDPError
from .models import Budget, navigation_allowed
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
    request_body: dict | None = None


class Network:
    def __init__(self, budget: Budget, hosts: list[str], local: bool):
        self.budget = budget
        self.hosts = hosts
        self.local = local
        self.requests = {}
        self.on_finished = None
        self.total = 0
        self.warnings = []

    def response_meta(self, identity: str, response: dict):
        record = self.requests.get(identity)
        if record:
            record.status = int(response.get("status", 0))
            record.mime_type = response.get("mimeType", "")

    def event(self, message):
        kind = message.get("method")
        params = message.get("params", {})
        identity = params.get("requestId", "")
        if kind == "Network.requestWillBeSent":
            if redirect := params.get("redirectResponse"):
                self.response_meta(identity, redirect)
            request = params.get("request", {})
            url = request.get("url", "")
            if params.get("type") == "Document" and not navigation_allowed(
                url, self.hosts, self.local
            ):
                raise CDPError("Navigation is outside authorized target hosts")
            is_new = identity not in self.requests
            if is_new:
                if len(self.requests) >= self.budget.max_requests:
                    raise CDPError("Request metadata budget exceeded")
                self.requests[identity] = NetworkRecord(
                    identity, url, params.get("type", ""), request.get("method", "")
                )
            record = self.requests[identity]
            record.url = url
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
        elif kind == "Network.loadingFailed" and identity in self.requests:
            self.requests[identity].error = params.get("errorText", "")[:300]
        elif kind == "Network.loadingFinished" and self.on_finished:
            self.on_finished(identity)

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
                    "entries": [
                        {
                            "request": {
                                "method": record["method"],
                                "url": record["url"],
                                "postData": _har_post_data(record.get("request_body"), store),
                            },
                            "response": {
                                "status": record["status"],
                                "content": _har_content(record.get("body")),
                            },
                        }
                        for record in result
                    ],
                }
            },
        )


def _har_post_data(artifact, store):
    if not artifact or not artifact.get("path"):
        return None
    try:
        text = (store.directory / artifact["path"]).read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError):
        text = "[sealed binary body artifact]"
    return {
        "mimeType": "application/json",
        "text": text,
        "artifact": artifact,
    }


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
):
    allowed = BASELINE | METHODS | (frozenset({"Runtime.evaluate"}) if client else frozenset())
    if thumbnail:
        allowed |= THUMBNAIL_METHODS
    async with JSONSocket(endpoint, allowed, budget.command_seconds) as socket:
        network = Network(budget, hosts, local)

        async def handler(message):
            if thumbnail and message.get("method") == "Page.screencastFrame":
                thumbnail.events.put_nowait(message["params"])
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
            record = network.requests.get(identity)
            if record and record.resource_type != "Document" and identity not in reads:
                reads[identity] = asyncio.create_task(read_body(identity))

        network.on_finished = finished
        try:
            navigation = await socket.call("Page.navigate", {"url": target})
            if navigation.get("errorText"):
                raise CDPError(navigation["errorText"])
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
        network.storage(store, bodies, fallback)
        store.json("page.json", page)
        store.json("cdp-commands.json", socket.audit())
        return {
            "network_requests": len(network.requests),
            "blocked": any(item.status in {401, 403, 429} for item in network.requests.values()),
            "body_bytes": network.total,
            "body_capture_warnings": len(network.warnings),
        }
