"""Local evidence about scripts. Never execute captured source or contact a service."""

from __future__ import annotations

import hashlib
import re
import sqlite3
import time
from collections import Counter, defaultdict
from contextlib import closing
from pathlib import Path
from urllib.parse import urlsplit

from .errors import AnalysisError
from .storage import body_path

DIGEST = re.compile(r"[a-f0-9]{64}")
SIGNALS = {
    "storage-reference": rb"\b(?:localStorage|sessionStorage|document\s*\.\s*cookie)\b",
    "key-event": rb"\b(?:keydown|keyup|keypress)\b",
    "outbound-api": rb"\b(?:fetch|sendBeacon|XMLHttpRequest)\b",
    "instruction-text": rb"ignore\s+(?:all\s+)?(?:previous|prior)\s+instructions",
}


def hints(source: bytes) -> list[str]:
    return [label for label, pattern in SIGNALS.items() if re.search(pattern, source, re.I)]


def classify(digest, indicators, denied):
    if digest and digest in denied:
        return "known-malicious", "local hash list"
    if "instruction-text" in indicators:
        return "review", "possible agent-directed instructions"
    if {"key-event", "storage-reference"}.intersection(indicators) and (
        "outbound-api" in indicators or "cross-host-post" in indicators
    ):
        return "review", "input or storage references alongside network indicators"
    return "unknown", "insufficient evidence"


def read_list(path):
    if path is None or not path.exists():
        return set()
    if path.stat().st_size > 4_194_304:
        raise AnalysisError("Hash list exceeds 4 MiB")
    entries = set(path.read_text(encoding="utf-8").lower().split())
    if not all(DIGEST.fullmatch(value) for value in entries):
        raise AnalysisError("Expected SHA-256 digests in the local hash list")
    return entries


def script_response(record):
    return (
        record.get("resource_type") == "Script"
        and 200 <= (record.get("status") or 0) < 300
        and record.get("status") not in {204, 205, 206}
        and record.get("finished", True)
        and not record.get("error")
    )


def inventory(root, network, traces, denied):
    """Keep actual requests, static hints and observed engine operations separate."""
    scripts = [item for item in network if script_response(item)]
    frequencies = Counter(item["url"] for item in scripts)
    initiated = defaultdict(list)
    for record in network:
        caller = record.get("initiator") or {}
        if caller.get("type") == "script" and caller.get("url"):
            initiated[caller["url"]].append(record)
    result = []
    remaining = 67_108_864
    for item in scripts:
        url = item["url"]
        digest, signals = None, []
        artifact = item.get("body")
        if artifact and not item.get("body_fallback"):
            path = body_path(root, artifact)
            size = path.stat().st_size
            if size > 4_194_304 or size > remaining:
                raise AnalysisError("Script analysis byte limit exceeded")
            remaining -= size
            source = path.read_bytes()
            digest = hashlib.sha256(source).hexdigest()
            if digest != artifact.get("sha256"):
                raise AnalysisError("Script digest disagrees with the body")
            signals = hints(source)
        requests = initiated[url] if frequencies[url] == 1 else []
        if any(
            req.get("method") == "POST" and urlsplit(req["url"]).hostname != urlsplit(url).hostname
            for req in requests
        ):
            signals.append("cross-host-post")
        label, reason = classify(digest, signals, denied)
        result.append(
            dict(
                kind="response",
                url=url,
                sha256=digest,
                request_id=item.get("request_id"),
                classification=label,
                reason=reason,
                indicators=signals,
                initiated_requests=len(requests) if frequencies[url] == 1 else None,
            )
        )
    for script in traces:
        digest = script.source_sha256 if script.source_complete else None
        label, reason = classify(digest, [], denied)
        result.append(
            dict(
                kind="trace",
                url=script.url,
                sha256=digest,
                script_id=script.script_id,
                isolate=script.isolate_id,
                trace_file=script.trace_file,
                classification=label,
                reason=reason,
                operations=dict(Counter(operation.kind for operation in script.operations)),
                parent_chain=script.parent_chain,
            )
        )
    return result


def remember(directory: Path, rows, *, clear=False):
    """Opt-in, bounded history. Never store page text, URLs, source, or cookies."""
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    path = directory / "scripts.sqlite3"
    if path.is_symlink():
        raise AnalysisError("History database must be a regular file")
    path.touch(mode=0o600, exist_ok=True)
    now = int(time.time())
    with closing(sqlite3.connect(path)) as db, db:
        db.execute("PRAGMA secure_delete=ON")
        db.execute("""CREATE TABLE IF NOT EXISTS scripts (
            digest TEXT PRIMARY KEY, first_seen INTEGER, last_seen INTEGER, sightings INTEGER
        )""")
        if clear:
            db.execute("DELETE FROM scripts")
            return
        db.execute("DELETE FROM scripts WHERE last_seen < ?", (now - 30 * 86400,))
        seen = {}
        for row in rows:
            digest = row.get("sha256")
            if not digest:
                continue
            if not isinstance(digest, str) or not DIGEST.fullmatch(digest):
                raise AnalysisError("Invalid script digest")
            if digest not in seen:
                db.execute(
                    """
                    INSERT INTO scripts VALUES (?, ?, ?, 1)
                    ON CONFLICT(digest) DO UPDATE SET last_seen=?, sightings=sightings+1
                """,
                    (digest, now, now, now),
                )
                seen[digest] = db.execute(
                    "SELECT first_seen, sightings FROM scripts WHERE digest=?", (digest,)
                ).fetchone()
            row["first_seen"], row["sightings"] = seen[digest]
        db.execute("""DELETE FROM scripts WHERE digest IN (
            SELECT digest FROM scripts ORDER BY last_seen DESC, rowid DESC LIMIT -1 OFFSET 10000
        )""")
