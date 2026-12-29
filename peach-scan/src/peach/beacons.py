"""Structured, bounded beacon extraction from captured loopback/lab exchanges."""

from __future__ import annotations

import hashlib
import json
from pathlib import Path

from .storage import body_path


def candidate_payloads(request_records, capture_root: Path):
    """Return parsed POST bodies that look like lab sensor beacons.

    The capture directory is immutable. We read only already-validated body
    artifacts referenced by network.json; no network request is made.
    """
    found = []
    for record in request_records:
        if not isinstance(record, dict):
            continue
        if str(record.get("method", "")).upper() != "POST":
            continue
        url = str(record.get("url", "")).split("?", 1)[0]
        if not (url.endswith("/beacon") or url.endswith("/lab/beacon")):
            continue
        artifact = record.get("request_body") or record.get("body") or record.get("response_body")
        if not artifact or not artifact.get("path"):
            continue
        try:
            body = body_path(capture_root, artifact)
            if body.stat().st_size > 1_048_576:
                continue
            data = body.read_bytes()
        except (OSError, KeyError):
            continue
        if len(data) > 1_048_576:
            continue
        try:
            payload = json.loads(data.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            continue
        if isinstance(payload, dict):
            found.append(
                {
                    "url": record.get("url", ""),
                    "body_sha256": hashlib.sha256(data).hexdigest(),
                    "payload": payload,
                }
            )
    return found


def sensor_summary(payloads):
    """Extract only the ground-truth fields defined by the lab sensor schema."""
    summaries = []
    for item in payloads:
        payload = item.get("payload") or {}
        if payload.get("schema") != "peach.lab.sensor.v1":
            continue
        summaries.append(
            {
                "schema": payload["schema"],
                "tampered": payload.get("tampered"),
                "tamperSignals": payload.get("tamperSignals", []),
                "fingerprint_executed": bool(
                    isinstance(payload.get("fingerprintStage"), dict)
                    and payload["fingerprintStage"].get("executed")
                ),
                "clean_realm_webdriver": payload.get("cleanRealmWebdriver"),
                "inband_hook_events": payload.get("inbandHookEventsObserved", 0),
                "inband_hook_targets": payload.get("inbandHookTargetsObserved", []),
                "inband_hook_observed_main_navigator_webdriver": bool(
                    payload.get("inbandHookObservedMainNavigatorWebdriver")
                ),
                "worker_probe_present": bool(
                    isinstance(payload.get("fingerprintStage"), dict)
                    and isinstance(payload["fingerprintStage"].get("workerResult"), dict)
                ),
                "body_sha256": item.get("body_sha256"),
            }
        )
    return summaries
