"""Offline analysis of a self-contained capture directory. No network access."""

from __future__ import annotations

import hashlib
import html
import json
from collections import Counter
from pathlib import Path

from . import SCHEMA_VERSION
from .errors import AnalysisError
from .beacons import candidate_payloads, sensor_summary
from .vv8 import TraceReader

VENDORS = {
    "BotD": ["botd", "cdn.jsdelivr.net/npm/@fpjs-incubator/botd"],
    "FingerprintJS": ["fpjs.io", "fpnpmcdn.net", "fingerprint.com"],
    "DataDome": ["datadome.co", "dd.js"],
    "HUMAN / PerimeterX": ["perimeterx.net", "px-cdn.net", "/px/"],
    "reCAPTCHA": ["google.com/recaptcha", "gstatic.com/recaptcha"],
    "Cloudflare Turnstile": ["challenges.cloudflare.com/turnstile"],
    "Akamai": ["akamaizoom", "akamaihd.net"],
}


def load_capture(path: Path):
    root = path.resolve()
    manifest_path = root / "manifest.json"
    if (
        not manifest_path.is_file()
        or manifest_path.is_symlink()
        or manifest_path.stat().st_size > 1_048_576
    ):
        raise AnalysisError("A regular manifest.json under 1 MiB is required")
    manifest = json.loads(manifest_path.read_text())
    if manifest.get("schema_version") != SCHEMA_VERSION:
        raise AnalysisError("Unsupported capture schema")
    if manifest.get("mode") not in {"scan", "client"}:
        raise AnalysisError("Capture must declare mode")
    if manifest.get("status") == "failed":
        reason = manifest.get("failure") or {}
        raise AnalysisError(
            f"This run failed and holds no capture: {reason.get('type')}: {reason.get('message')}"
        )
    try:
        entries = json.loads((root / "artifacts.json").read_text())
    except (OSError, ValueError) as error:
        raise AnalysisError("The artifact inventory is missing or unreadable") from error
    if not isinstance(entries, list):
        raise AnalysisError("Artifacts inventory must be an array")
    listed = set()
    for entry in entries:
        if (
            not isinstance(entry, dict)
            or set(entry) != {"path", "bytes", "sha256"}
            or not isinstance(entry["path"], str)
            or not isinstance(entry["sha256"], str)
            or not isinstance(entry["bytes"], int)
        ):
            raise AnalysisError("Bad capture inventory")
        relative = entry["path"]
        path_obj = Path(relative)
        if path_obj.is_absolute() or ".." in path_obj.parts or relative in listed:
            raise AnalysisError("Artifact escapes capture directory or is listed twice")
        listed.add(relative)
        artifact = root / relative
        # Looked at as listed, each directory on the way included: a resolved path never
        # looks like a symlink.
        directories = artifact.parents[: len(path_obj.parts) - 1]
        if any(part.is_symlink() for part in (artifact, *directories)):
            raise AnalysisError(f"Artifact is reached through a symlink: {relative}")
        if not artifact.is_file():
            raise AnalysisError(f"Artifact missing: {relative}")
        data = artifact.read_bytes()
        if len(data) != entry["bytes"] or hashlib.sha256(data).hexdigest() != entry["sha256"]:
            raise AnalysisError(f"Integrity failure: {relative}")
    if "manifest.json" not in listed:
        raise AnalysisError("The inventory does not cover manifest.json")
    for found in root.rglob("*"):
        if found.is_dir() and not found.is_symlink():
            continue
        relative = found.relative_to(root).as_posix()
        # Finder leaves .DS_Store in any folder it has shown; nothing reads it.
        if relative not in listed and relative != "artifacts.json" and found.name != ".DS_Store":
            raise AnalysisError(f"File is not in the sealed inventory: {relative}")
    return root, manifest


def extract_evidence(network, scripts):
    matches = {}
    source_urls = set()
    for script in scripts:
        if script.url:
            source_urls.add(script.url)
    for record in network:
        for vendor, tokens in VENDORS.items():
            if any(token in record["url"].lower() for token in tokens):
                matches.setdefault(vendor, []).append(record["url"])
    reports = []
    for vendor in sorted(set(matches) | {"Cloudflare Turnstile"} & set(source_urls)):
        evidence = matches.get(vendor, [])
        if evidence:
            urls = evidence
            status = "loaded"
            confidence = "medium"
        else:
            urls = [url for url in source_urls if "challenges.cloudflare.com/turnstile" in url]
            if not urls:
                continue
            status = "suspected"
            confidence = "low"
        trace_ids = [
            script.script_id for script in scripts if script.url in urls and script.active_lines
        ]
        if trace_ids:
            status = "executed"
            confidence = "high"
        reports.append(
            {
                "detector": vendor,
                "status": status,
                "confidence": confidence,
                "evidence": urls,
                "native_executed_script_ids": trace_ids,
                "source_hashes": [script.source_sha256 for script in scripts if script.url in urls],
                "inferred_block": False,
                "vendor_verdict_known": False,
            }
        )
    return reports


def analyze(path: Path, output: Path | None = None):
    root, manifest = load_capture(path)
    network = json.loads((root / "network.json").read_text())
    if not isinstance(network, list):
        raise AnalysisError("Network capture must be an array")
    traces = []
    warnings = []
    trace_dir = root / "traces"
    if trace_dir.exists():
        for record in sorted(trace_dir.rglob("*")):
            if record.is_dir():
                continue
            if not record.is_file() or record.is_symlink() or record.suffix not in {".log", ".txt"}:
                raise AnalysisError("Unexpected native trace file")
            reader = TraceReader()
            traces += reader.read(record)
            warnings += reader.warnings
        if manifest["mode"] == "scan" and not traces:
            warnings.append({"kind": "native-trace-empty-or-engine-format-unsupported"})
    elif manifest["mode"] == "scan":
        warnings.append({"kind": "no-native-visiblev8-trace-available", "inference": "not_known"})
    findings = extract_evidence(network, traces)
    beacons = candidate_payloads(network, root)
    sensor = sensor_summary(beacons)
    isolate_ids = sorted({script.isolate_id for script in traces if script.isolate_id})
    origin_values = sorted({script.origin for script in traces if script.origin})
    # One pass over the operations. Repeated operations share one tuple of fields, so
    # what a tuple mentions is worked out once and remembered by the tuple's identity.
    by_origin = Counter()
    mentions = {}
    to_data_url = hardware_concurrency = 0
    for script in traces:
        for op in script.operations:
            by_origin[op.origin] += 1
            found = mentions.get(id(op.fields))
            if found is None:
                found = mentions[id(op.fields)] = (
                    any("toDataURL" in part for part in op.fields),
                    any("hardwareConcurrency" in part for part in op.fields),
                )
            to_data_url += found[0]
            hardware_concurrency += found[1]
    urls = {}
    for script in traces:
        urls.setdefault((script.trace_file, script.isolate_id, script.script_id), script.url)
    blocked = any(record.get("status") in {401, 403, 429} for record in network)
    report = {
        "schema_version": SCHEMA_VERSION,
        "mode": "offline-analysis",
        "input_manifest": manifest,
        "findings": findings,
        "network_count": len(network),
        "access_outcome": "explicit-denial" if blocked else "not-inferred",
        "native_trace_coverage": bool(traces),
        "native_trace_records": len(traces),
        "isolate_ids": isolate_ids,
        "origin_values": origin_values,
        "host_operation_count": sum(by_origin.values()),
        "host_operations_by_origin": {origin: by_origin[origin] for origin in sorted(by_origin)},
        "fingerprint_operations_observed": {
            "to_data_url": to_data_url,
            "worker_hardware_concurrency": hardware_concurrency,
        },
        "beacons": beacons,
        "sensor": sensor,
        "dynamic_scripts": [
            {
                "script_id": script.script_id,
                "url": script.url,
                "parent_id": script.parent_id,
                "parent_chain": script.parent_chain,
                "loader_url": urls.get(
                    (script.trace_file, script.isolate_id, script.parent_chain[0]), ""
                ),
                "source_sha256": script.source_sha256,
                "source_complete": script.source_complete,
                "active_script_executions": len(script.active_lines),
            }
            for script in traces
            if script.parent_chain
        ],
        "unattributed_scripts": [
            script.script_id for script in traces if not script.url and not script.parent_chain
        ],
        "warnings": warnings,
        "not_inferred": [
            "script loading is not proof of execution or of a vendor verdict",
            "source hashes identify recorded bytes, not invisibility or upstream hash labels",
            "server classification, automation, TLS, reputation, and behavioral decisions are unmeasured here",
        ],
    }
    if output:
        output.mkdir(exist_ok=True, parents=True)
        (output / "analysis.json").write_text(json.dumps(report, indent=2) + "\n")
        (output / "analysis.html").write_text(render_report(report))
    return report


def differential(left: Path, right: Path, output: Path | None = None):
    """Compare two completed captures using immutable ground-truth fields.

    Intended for loopback lab clean-vs-hooked comparisons. This does not infer
    vendor verdicts or general site behavior from differing captures.
    """
    left_root, left_manifest = load_capture(left)
    right_root, right_manifest = load_capture(right)
    left_report = analyze(left_root)
    right_report = analyze(right_root)
    left_sensor = left_report.get("sensor", [])
    right_sensor = right_report.get("sensor", [])

    def flattened(sensors):
        return {
            "count": len(sensors),
            "tampered": [bool(item.get("tampered")) for item in sensors],
            "tamper_signals": [
                signal for item in sensors for signal in (item.get("tamperSignals") or [])
            ],
            "fingerprint_executed": [bool(item.get("fingerprint_executed")) for item in sensors],
            "inband_hook_events": [int(item.get("inband_hook_events", 0)) for item in sensors],
            "inband_hook_targets": [
                target for item in sensors for target in (item.get("inband_hook_targets") or [])
            ],
            "worker_probe_present": [bool(item.get("worker_probe_present")) for item in sensors],
        }

    result = {
        "schema_version": SCHEMA_VERSION,
        "mode": "lab-differential",
        "native_early_bailout_detected": (
            left_report.get("fingerprint_operations_observed", {}).get("to_data_url", 0) > 0
            and right_report.get("fingerprint_operations_observed", {}).get("to_data_url", 0) == 0
        )
        if left_report.get("native_trace_coverage") and right_report.get("native_trace_coverage")
        else None,
        "left_capture": str(left_root),
        "right_capture": str(right_root),
        "left_sensor": flattened(left_sensor),
        "right_sensor": flattened(right_sensor),
        "clean_baseline_detected": bool(left_sensor)
        and all(
            not item.get("tampered") and item.get("fingerprint_executed") for item in left_sensor
        ),
        "hooked_early_bailout_detected": bool(right_sensor)
        and all(
            item.get("tampered") and not item.get("fingerprint_executed") for item in right_sensor
        ),
        "left_native_isolates": left_report.get("isolate_ids", []),
        "right_native_isolates": right_report.get("isolate_ids", []),
        "caveat": "Difference demonstrated only for these loopback fixture pages; not a production anti-bot or stealth verdict",
    }
    if output:
        output.mkdir(exist_ok=True, parents=True)
        (output / "differential.json").write_text(json.dumps(result, indent=2) + "\n")
    return result


def render_report(report):
    entries = []
    for item in report["findings"]:
        evidence = "".join(f"<li>{html.escape(v)}</li>" for v in item["evidence"])
        entries.append(
            f"<article><h2>{html.escape(item['detector'])}</h2><p><b>{html.escape(item['status'])}</b> · confidence {html.escape(item['confidence'])}</p><ul>{evidence}</ul></article>"
        )
    return (
        "<!doctype html><html lang='en'><meta charset='utf-8'><title>Peach evidence report</title><style>body{max-width:960px;margin:3rem auto;font:16px/1.5 system-ui;background:#f6f7fb;color:#172034}article{background:white;padding:1rem 1.5rem;border-radius:1rem;margin:1rem 0;border:1px solid #dce1ed}h1{color:#15234a}</style><h1>Offline acquisition evidence</h1><p>Script names and recorded execution are not vendor verdicts. This report makes no claim of undetectability.</p>"
        + "".join(entries)
        + "</html>"
    )


def compare(left: Path, right: Path, output: Path | None = None):
    left_root, a = load_capture(left)
    right_root, b = load_capture(right)
    left_engine = a.get("engine", {}).get("family", a.get("family", "unknown"))
    right_engine = b.get("engine", {}).get("family", b.get("family", "unknown"))
    if left_engine.startswith("firefox") or left_engine.startswith("webdriver-bidi"):
        left_family_name = "firefox"
    else:
        left_family_name = "chromium" if left_engine.startswith("chromium") else left_engine
    if right_engine.startswith("firefox") or right_engine.startswith("webdriver-bidi"):
        right_family_name = "firefox"
    else:
        right_family_name = right_engine
    result = {
        "schema_version": SCHEMA_VERSION,
        "left_capture": str(left_root),
        "engine_family_mismatch": left_family_name != right_family_name,
        "right_capture": str(right_root),
        "engine_family_mismatch": left_family_name != right_family_name,
        "left_engine": left_family_name,
        "right_engine": right_family_name,
        "note": "Comparing VV8 Chromium and Firefox is not an apples-to-apples baseline"
        if left_family_name != right_family_name
        else "Same engine family, not proof of equivalent environment",
        "measurement_mode": "local laboratory comparison only",
    }
    if output:
        output.mkdir(exist_ok=True, parents=True)
        (output / "comparison.json").write_text(json.dumps(result, indent=2) + "\n")
    return result
