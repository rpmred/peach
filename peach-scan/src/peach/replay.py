"""Answer a visit's requests from an earlier capture, so the site is not asked again.

One live visit, then as many offline ones as an experiment needs. Anything the capture
does not hold is refused, not fetched: a replayed visit makes no request to the network.
Cookies are not replayed, because a capture never stores their values.
"""

from __future__ import annotations

import hashlib
import json
from pathlib import Path

from .errors import AnalysisError
from .storage import body_path

METHODS = frozenset({"Fetch.enable", "Fetch.fulfillRequest", "Fetch.failRequest"})
# Headers that described the bytes on the wire, not the decoded body that was stored.
DROPPED = {"content-length", "content-encoding", "transfer-encoding", "connection", "keep-alive"}


class Replay:
    def __init__(self, capture: Path):
        from .analysis import load_capture

        self.root, _ = load_capture(capture)
        try:
            network = json.loads((self.root / "network.json").read_text())
        except (OSError, ValueError) as error:
            raise AnalysisError("The capture to replay has no readable network.json") from error
        self.index: dict[tuple[str, str], tuple[int, list, str]] = {}
        self.served = 0
        self.missed: list[str] = []
        for record in network if isinstance(network, list) else []:
            if not isinstance(record, dict):
                continue
            method = record.get("method") or "GET"
            hops = record.get("redirects") or []
            for hop in hops:
                if hop.get("location") and 300 <= int(hop.get("status", 0)) < 400:
                    onward = [{"name": "location", "value": hop["location"]}]
                    self.index.setdefault((method, hop["url"]), (int(hop["status"]), onward, ""))
            status = int(record.get("status") or 0)
            if not 100 <= status <= 599:
                continue  # Never answered when it was captured, so not answered now.
            headers = [
                {"name": name, "value": value}
                for name, value in (record.get("response_headers") or {}).items()
                if name not in DROPPED and value != "[redacted]"
            ]
            answer = (status, headers, (record.get("body") or {}).get("path", ""))
            self.index.setdefault((method, record["url"]), answer)
            if hops:
                # A redirect may turn a POST into a GET; the record keeps the first method.
                self.index.setdefault(("GET", record["url"]), answer)

    def begin(self) -> None:
        self.served, self.missed = 0, []

    def lookup(self, method: str, url: str):
        """(status, headers, body) for a request, or None if the capture has no answer."""
        found = self.index.get((method, url))
        if found is None:
            self.missed.append(url[:2000])
            return None
        status, headers, path = found
        self.served += 1
        return status, headers, body_path(self.root, {"path": path}).read_bytes() if path else b""

    def source(self) -> dict:
        manifest = (self.root / "manifest.json").read_bytes()
        return {"capture": str(self.root), "manifest_sha256": hashlib.sha256(manifest).hexdigest()}

    def summary(self) -> dict:
        return {"served": self.served, "missed": self.missed[:100]}
