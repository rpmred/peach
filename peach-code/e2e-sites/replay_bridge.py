"""Offline HTTP mount backed by peach-scan's cryptographically verified Replay engine."""

from __future__ import annotations

import sys
import threading
from pathlib import Path
from typing import Any

_REPO_ROOT = Path(__file__).resolve().parents[2]
_PEACH_SCAN_SRC = str(_REPO_ROOT / "peach-scan" / "src")
if _PEACH_SCAN_SRC not in sys.path:
    sys.path.append(_PEACH_SCAN_SRC)

from peach.replay import Replay  # noqa: E402

DEFAULT_CAPTURE_DIR = Path(__file__).resolve().parent / "fixtures" / "replay-capture"
DEFAULT_UPSTREAM_ORIGIN = "https://shop-archive.example"


class ReplayMount:
    """Serves a sealed peach-scan capture deterministically under `/replay/*`."""

    def __init__(
        self,
        capture_dir: Path = DEFAULT_CAPTURE_DIR,
        upstream_origin: str = DEFAULT_UPSTREAM_ORIGIN,
    ) -> None:
        self.capture_dir = Path(capture_dir)
        self.upstream_origin = upstream_origin.rstrip("/")
        self._lock = threading.Lock()
        self._replay = Replay(self.capture_dir)
        self._manifest_short = self._replay.source()["manifest_sha256"][:16]

    def reset(self) -> None:
        with self._lock:
            self._replay.begin()

    def snapshot(self) -> dict[str, Any]:
        with self._lock:
            return {"source": self._replay.source(), "summary": self._replay.summary()}

    def lookup(self, method: str, mount_path: str) -> tuple[int, dict[str, str], bytes] | None:
        """Resolve `/replay/...` through `peach.replay.Replay`, rewriting same-origin redirects."""
        rel = mount_path.removeprefix("/replay") or "/"
        if not rel.startswith("/"):
            rel = "/" + rel
        upstream_url = f"{self.upstream_origin}{rel}"
        with self._lock:
            found = self._replay.lookup(method, upstream_url)
        if found is None:
            return None
        status, raw_headers, body = found
        headers: dict[str, str] = {}
        for item in raw_headers:
            name = str(item["name"])
            value = str(item["value"])
            if name.lower() == "location" and value.startswith(self.upstream_origin):
                suffix = value.removeprefix(self.upstream_origin) or "/"
                value = f"/replay{suffix}"
            headers[name] = value
        headers["X-Peach-Replay"] = "hit"
        headers["X-Peach-Replay-Manifest"] = self._manifest_short
        return status, headers, body
