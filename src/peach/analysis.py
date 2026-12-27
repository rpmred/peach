"""Offline analysis of a self-contained capture directory. No network access."""

from __future__ import annotations

import html
import json
import re
from collections import Counter
from datetime import UTC, datetime
from pathlib import Path
from urllib.parse import urlsplit

from . import SCHEMA_VERSION
from .beacons import candidate_payloads, sensor_summary
from .errors import AnalysisError
from .intelligence import inventory, read_list, remember, script_response
from .storage import file_digest
from .vv8 import TraceReader

VENDORS = {
    "BotD": ["botd", "cdn.jsdelivr.net/npm/@fpjs-incubator/botd"],
    "FingerprintJS": ["fpjs.io", "fpnpmcdn.net", "fingerprint.com"],
    # "/dd.js", not "dd.js": the bare name also matched add.js and the like.
    "DataDome": ["datadome.co", "/dd.js", "captcha-delivery.com"],
    "HUMAN / PerimeterX": ["perimeterx.net", "px-cdn.net", "px-cloud.net", "/px/"],
    "reCAPTCHA": ["google.com/recaptcha", "gstatic.com/recaptcha"],
    "Cloudflare Turnstile": ["challenges.cloudflare.com/turnstile"],
    "Akamai": ["akamaizoom", "akamaihd.net", "/akam/"],
    "hCaptcha": ["hcaptcha.com"],
    "Arkose Labs": ["arkoselabs.com", "funcaptcha.com"],
    "Imperva": ["/_incapsula_resource"],
    "Integral Ad Science": ["adsafeprotected.com"],
    "DoubleVerify": ["doubleverify.com", "dv.tech"],
    "Google ad traffic quality": ["adtrafficquality.google", "pagead2.googlesyndication.com/bg"],
}
# What a product looks for automation on behalf of. The rest defend access to the site.
KINDS = {
    "Integral Ad Science": "ad traffic verification",
    "DoubleVerify": "ad traffic verification",
    "Google ad traffic quality": "ad traffic verification",
    "Amazon FWCIM": "the site's own",
    "Amazon CSM": "the site's own",
    "Dynatrace": "performance monitoring",
}
# Properties that exist only under an automation tool, or only say whether one is driving
# the browser. A script that reads one is looking for automation; nothing else uses them.
PROBES = frozenset(
    {
        "webdriver",
        "callPhantom",
        "_phantom",
        "phantom",
        "__nightmare",
        "domAutomation",
        "domAutomationController",
        "_Selenium_IDE_Recorder",
        "_selenium",
        "calledSelenium",
        "__phantomas",
        "$chrome_asyncScriptInfo",
        "__lastWatirAlert",
        "__lastWatirConfirm",
        "__lastWatirPrompt",
    }
)
# Calls that ask whether a name is there. Selenium marks the page's root element, so a
# script looks for it with getAttribute("webdriver") as well as by reading a property.
CHECKS = frozenset(
    {
        "%getAttribute",
        "%hasAttribute",
        "%getAttributeNode",
        "%hasOwnProperty",
        "%getOwnPropertyDescriptor",
        "%__lookupGetter__",
    }
)
# Text that only a product's own script carries: Akamai's sensor keeps its state in
# "bmak", and Amazon's two say what they are. Used only to name a script that the engine
# has already seen looking for automation, never to find one.
SOURCE_MARKS = {
    "Akamai": ["bmak"],
    "Amazon FWCIM": ["FWCIMAssets"],
    "Amazon CSM": ["ue_csm"],
    "Dynatrace": ["dtrum"],
    "HUMAN / PerimeterX": ["_pxAppId"],
    "DataDome": ["ddjskey"],
    "Kasada": ["KPSDK"],
    "Imperva": ["reese84"],
}
MARKS = tuple(text for texts in SOURCE_MARKS.values() for text in texts)
# Automation tools by name, in any capitals. A script that carries one tests for it some
# way the engine does not log, most often a pattern run against the user agent.
TOOL_NAMES = ("headlesschrome", "phantomjs", "puppeteer", "playwright", "selenium", "webdriver")
# A flag the server wrote into the page saying what it took the visitor for.
PAGE_FLAG = re.compile(
    r'\\?"(isBot|is_bot|isRobot|isCrawler|isAutomated|isHeadless|botDetected|bot_detected)'
    r'\\?"\s*:\s*\\?"?(true|false|0|1)\b'
)
PROBE_PREFIXES = (
    "__webdriver",
    "__$webdriver",
    "__selenium",
    "__driver_",
    "__fxdriver",
    "$cdc_",
    "cdc_",
    "__playwright",
    "__pw_",
    "__puppeteer",
)
# Cookies and headers each product is known to use. A name ending in "*" is a prefix.
# These show that a product is in front of the site. They say nothing about its verdict.
SIGNALS = {
    "Akamai": {
        "cookies": ["_abck", "bm_sz", "ak_bmsc", "bm_sv", "bm_s", "bm_so", "bm_mi", "bm_lso"]
    },
    "DataDome": {"cookies": ["datadome"], "headers": ["x-datadome", "x-dd-b"]},
    "HUMAN / PerimeterX": {"cookies": ["_px2", "_px3", "_pxhd", "_pxvid", "_pxde"]},
    "Cloudflare Bot Management": {
        "cookies": ["__cf_bm", "cf_clearance"],
        "headers": ["cf-mitigated"],
    },
    "Imperva": {"cookies": ["visid_incap_*", "incap_ses_*", "nlbi_*", "reese84"]},
    "Kasada": {"cookies": ["kp_uidz", "kp_uidz-ssn"], "headers": ["x-kpsdk-ct", "x-kpsdk-cd"]},
    "reCAPTCHA": {"cookies": ["_grecaptcha"]},
}


def _named(name: str, patterns) -> bool:
    name = name.lower()
    return any(
        name.startswith(pattern[:-1]) if pattern.endswith("*") else name == pattern
        for pattern in patterns
    )


def signals(network) -> dict:
    """For each product, the cookies and headers seen that it is known to use."""
    found = {}
    for record in network:
        if not isinstance(record, dict):
            continue
        cookies = set(record.get("cookies_sent") or []) | set(record.get("cookies_set") or [])
        for hop in record.get("redirects") or []:
            cookies |= set(hop.get("cookies_set") or [])
        headers = set(record.get("request_headers") or {})
        headers |= set(record.get("response_headers") or {})
        for vendor, known in SIGNALS.items():
            seen_cookies = {name for name in cookies if _named(name, known.get("cookies", []))}
            seen_headers = {name for name in headers if _named(name, known.get("headers", []))}
            if seen_cookies or seen_headers:
                entry = found.setdefault(vendor, {"cookies": set(), "headers": set(), "urls": []})
                entry["cookies"] |= seen_cookies
                entry["headers"] |= seen_headers
                entry["urls"].append(record.get("url", ""))
    return found


def _probe_name(text: str) -> str:
    """The automation-only property a quoted name in a trace record is, or nothing."""
    if len(text) < 2 or text[0] != '"' or text[-1] != '"':
        return ""
    name = text[1:-1]
    return name if name in PROBES or name.startswith(PROBE_PREFIXES) else ""


def _probe(fields) -> str:
    """The automation-only property that a property read names, or nothing."""
    return _probe_name(fields[2]) if len(fields) >= 3 else ""


def _probe_call(fields) -> str:
    """The automation-only name a call asks about, as in getAttribute("webdriver")."""
    if len(fields) < 4 or fields[1] not in CHECKS:
        return ""
    return next((name for name in map(_probe_name, fields[3:6]) if name), "")


def _address(url: str) -> str:
    return url.split("?", 1)[0].split("#", 1)[0]


def probing(traces, probed, network) -> list[dict]:
    """The scripts the engine saw looking for automation-only properties.

    A script is named after a product, in this order: when its address is that product's;
    when a POST to the script's own address was answered with that product's cookie, since
    a sensor posts what it collected back to where it was served from; or when its source
    carries text only that product's script has. Otherwise it is left unnamed.
    """
    by_key = {(item.trace_file, item.isolate_id, item.script_id): item for item in traces}
    answered = {}
    for record in network:
        if record.get("method") != "POST":
            continue
        given = record.get("cookies_set") or []
        for vendor, known in SIGNALS.items():
            if any(_named(name, known.get("cookies", [])) for name in given):
                answered.setdefault(_address(record.get("url", "")), set()).add(vendor)
    groups = {}
    for script in traces:
        counts = probed.get(id(script))
        if not counts:
            continue
        owner = _owner(script, by_key)
        # One entry per script file: the same file running in two frames is one script,
        # and two inline scripts in one page are two.
        group = groups.setdefault(
            (_address(owner.url), owner.source_sha256),
            {"owner": owner, "scripts": 0, "reads": Counter(), "hashes": set(), "ids": []},
        )
        group["scripts"] += 1
        group["reads"].update(counts)
        group["ids"].append(script.script_id)
        if script.source_complete:
            group["hashes"].add(script.source_sha256)
    found = []
    for (address, digest), group in groups.items():
        detector, how = _whose(address, group["owner"], answered)
        found.append(
            {
                "script": address or "(no address)",
                "sha256": digest,
                "detector": detector,
                "attributed_by": how,
                "scripts": group["scripts"],
                "reads": sum(group["reads"].values()),
                "properties": sorted(group["reads"]),
                "script_ids": group["ids"],
                "source_sha256": sorted(group["hashes"]),
            }
        )
    return sorted(found, key=lambda item: (-item["reads"], item["script"], item["sha256"]))


def _owner(script, by_key):
    """The script file some code belongs to: eval and new Function code is its maker's."""
    owner = script
    for parent in script.parent_chain:
        if owner.url:
            break
        owner = by_key.get((script.trace_file, script.isolate_id, parent), owner)
    return owner


def _whose(address, owner, answered):
    """The product a script is, and what says so, or (None, None)."""
    names = vendor_names(address)
    if names:
        return names[0], "address"
    if len(answered.get(address, ())) == 1:
        return next(iter(answered[address])), "cookie"
    carried = [name for name, texts in SOURCE_MARKS.items() if set(texts) & set(owner.marks)]
    return (carried[0], "source") if carried else (None, None)


def mentioning(traces, probes) -> list[dict]:
    """Scripts that name automation tools in their source and were not seen looking.

    Weaker than a probe: the engine did not see this code look for anything. It is how a
    test of the user agent shows up, since running a pattern over a string is not logged.
    """
    by_key = {(item.trace_file, item.isolate_id, item.script_id): item for item in traces}
    seen = {(probe["script"], probe["sha256"]) for probe in probes}
    found = {}
    for script in traces:
        names = sorted(set(script.marks) & set(TOOL_NAMES))
        if not names:
            continue
        owner = _owner(script, by_key)
        address = _address(owner.url) or "(no address)"
        if (address, owner.source_sha256) in seen:
            continue
        detector, how = _whose(_address(owner.url), owner, {})
        entry = found.setdefault(
            (address, owner.source_sha256),
            {
                "script": address,
                "sha256": owner.source_sha256,
                "detector": detector,
                "attributed_by": how,
                "names": set(),
            },
        )
        entry["names"] |= set(names)
    return sorted(
        ({**entry, "names": sorted(entry["names"])} for entry in found.values()),
        key=lambda item: (item["script"], item["sha256"]),
    )


def page_flags(root: Path, network) -> list[dict]:
    """Flags in the page as the server sent it that say what it took the visitor for."""
    document = next((item for item in network if item.get("main_document")), None)
    relative = ((document or {}).get("body") or {}).get("path") or "page.html"
    path = root / relative
    if ".." in Path(relative).parts or not path.is_file() or path.stat().st_size > 16_777_216:
        return []
    counts = Counter(PAGE_FLAG.findall(path.read_text(encoding="utf-8", errors="replace")))
    address = (document or {}).get("url", "")
    return [
        {"name": name, "value": value, "count": count, "page": address}
        for (name, value), count in sorted(counts.items())
    ]


def with_probes(findings, probes) -> list[dict]:
    """Findings, with what the engine saw each product's scripts look for."""
    by_name = {item["detector"]: item for item in findings}
    unnamed = Counter(probe["script"] for probe in probes if not probe["detector"])
    for probe in probes:
        name = probe["detector"] or f"Unnamed script at {probe['script'][:200]}"
        if not probe["detector"] and unnamed[probe["script"]] > 1:
            # Several inline scripts in one page: told apart by what they contain.
            name += f" ({probe['sha256'][:12]})"
        finding = by_name.get(name)
        if finding is None:
            finding = by_name[name] = {
                "detector": name,
                "status": "probing",
                "confidence": "high",
                "evidence": [],
                "cookies": [],
                "headers": [],
                "native_executed_script_ids": [],
                "source_hashes": [],
                "inferred_block": False,
                "vendor_verdict_known": False,
            }
            findings.append(finding)
        elif finding["status"] != "executed":
            if finding["status"] == "present":
                # Known only by its cookie until now, and the addresses listed were every
                # request that carried it. The script itself is better evidence.
                finding["evidence"] = []
            finding["status"], finding["confidence"] = "executed", "high"
        if probe["script"] not in finding["evidence"]:
            finding["evidence"].append(probe["script"])
        finding["native_executed_script_ids"] = sorted(
            {*finding["native_executed_script_ids"], *probe["script_ids"]}
        )
        finding["source_hashes"] = sorted({*finding["source_hashes"], *probe["source_sha256"]})
        finding["automation_probes"] = sorted(
            {*finding.get("automation_probes", []), *probe["properties"]}
        )
    return findings


def with_mentions(findings, mentions, flags) -> list[dict]:
    """Findings, with the scripts that only name automation and the page's own flags."""
    by_name = {item["detector"]: item for item in findings}
    unnamed = Counter(item["script"] for item in mentions if not item["detector"])
    blank = {
        "confidence": "low",
        "cookies": [],
        "headers": [],
        "native_executed_script_ids": [],
        "source_hashes": [],
        "inferred_block": False,
        "vendor_verdict_known": False,
    }
    for mention in mentions:
        name = mention["detector"] or f"Unnamed script at {mention['script'][:200]}"
        if not mention["detector"] and unnamed[mention["script"]] > 1:
            name += f" ({mention['sha256'][:12]})"
        finding = by_name.get(name)
        if finding is None:
            finding = by_name[name] = {"detector": name, "status": "mentions", "evidence": []}
            finding.update(blank)
            findings.append(finding)
        if mention["script"] not in finding["evidence"]:
            finding["evidence"].append(mention["script"])
        finding["names_in_source"] = sorted(
            {*finding.get("names_in_source", []), *mention["names"]}
        )
    for flag in flags:
        # The one place a capture shows a verdict: the server's own, written in the page.
        finding = {
            "detector": f"Flag in the page: {flag['name']}",
            "status": "flagged",
            "evidence": [flag["page"]],
            "verdict": f"{flag['name']}={flag['value']}",
            **blank,
            "confidence": "high",
            "vendor_verdict_known": True,
        }
        findings.append(finding)
    for finding in findings:
        finding.setdefault("automation_probes", [])
        finding.setdefault("names_in_source", [])
        if finding["detector"].startswith("Unnamed script at "):
            finding["kind"] = "unnamed"
        elif finding["detector"].startswith("Flag in the page: "):
            finding["kind"] = "the site's own"
        else:
            finding["kind"] = KINDS.get(finding["detector"], "access defence")
    return sorted(findings, key=lambda item: item["detector"].lower())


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
        if file_digest(artifact) != (entry["sha256"], entry["bytes"]):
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


def vendor_names(url):
    try:
        parts = urlsplit(url)
        host = (parts.hostname or "").rstrip(".")
    except ValueError:
        return []
    if not host or parts.scheme not in {"https", "http"}:
        return []
    path = parts.path.lower()
    found = []
    for vendor, tokens in VENDORS.items():
        for token in tokens:
            domain, separator, route = token.partition("/")
            if domain and "." in domain:
                if host != domain and not host.endswith("." + domain):
                    continue
                if separator and path != "/" + route and not path.startswith("/" + route + "/"):
                    continue
            elif separator:
                if token.endswith("/"):
                    if not path.startswith(token):
                        continue
                elif not path.endswith(token):
                    continue
            elif path.rsplit("/", 1)[-1] not in {token, token + ".js", token + ".min.js"}:
                continue
            found.append(vendor)
            break
    return found


def extract_evidence(network, scripts):
    matches = {}
    for record in network:
        if script_response(record):
            for vendor in vendor_names(record["url"]):
                matches.setdefault(vendor, []).append(record["url"])
    signalled = signals(network)
    native = {}
    for script in scripts:
        for vendor in vendor_names(script.url):
            native.setdefault(vendor, []).append(script)
    reports = []
    for vendor in sorted(set(matches) | set(signalled) | set(native)):
        evidence = matches.get(vendor, [])
        signal = signalled.get(vendor, {"cookies": set(), "headers": set(), "urls": []})
        attributed = native.get(vendor, [])
        urls = list(dict.fromkeys(evidence + [script.url for script in attributed]))
        trace_ids = [script.script_id for script in attributed if script.active_lines]
        if trace_ids:
            status, confidence = "executed", "high"
        elif evidence:
            status, confidence = "loaded", "medium"
        elif vendor in signalled:
            status, confidence = "present", "medium"
            urls = signal["urls"]
        else:
            status, confidence = "suspected", "low"
        reports.append(
            {
                "detector": vendor,
                "status": status,
                "confidence": confidence,
                "evidence": urls,
                "cookies": sorted(signal["cookies"]),
                "headers": sorted(signal["headers"]),
                "native_executed_script_ids": trace_ids,
                "source_hashes": [
                    script.source_sha256 for script in attributed if script.source_complete
                ],
                "inferred_block": False,
                "vendor_verdict_known": False,
            }
        )
    return reports


def analyze(path: Path, output: Path | None = None, *, history=None, denylist=None):
    root, manifest = load_capture(path)
    if output is not None and output.resolve().is_relative_to(root):
        raise AnalysisError("Keep analysis reports outside the capture")
    network = json.loads((root / "network.json").read_text())
    if not isinstance(network, list) or not all(
        isinstance(entry, dict) and isinstance(entry.get("url"), str)
        and isinstance(entry.get("status", 0), int)
        for entry in network
    ):
        raise AnalysisError("Expected network records with URL and optional numeric status")
    traces = []
    warnings = []
    trace_dir = root / "traces"
    if trace_dir.exists():
        for record in sorted(trace_dir.rglob("*")):
            if record.is_dir():
                continue
            if not record.is_file() or record.is_symlink() or record.suffix not in {".log", ".txt"}:
                raise AnalysisError("Unexpected native trace file")
            reader = TraceReader(MARKS, TOOL_NAMES)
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
    probed = {}
    to_data_url = hardware_concurrency = 0
    for script in traces:
        for op in script.operations:
            by_origin[op.origin] += 1
            found = mentions.get(id(op.fields))
            if found is None:
                found = mentions[id(op.fields)] = (
                    any("toDataURL" in part for part in op.fields),
                    any("hardwareConcurrency" in part for part in op.fields),
                    _probe(op.fields),
                    _probe_call(op.fields),
                )
            to_data_url += found[0]
            hardware_concurrency += found[1]
            asked = found[2] if op.kind == "g" else found[3] if op.kind == "c" else ""
            if asked:
                probed.setdefault(id(script), Counter())[asked] += 1
    probes = probing(traces, probed, network)
    mentions = mentioning(traces, probes)
    flags = page_flags(root, network)
    findings = with_mentions(with_probes(findings, probes), mentions, flags)
    urls = {}
    for script in traces:
        urls.setdefault((script.trace_file, script.isolate_id, script.script_id), script.url)
    blocked = any(
        record.get("main_document") and record.get("status") in {401, 403, 429}
        for record in network
    )
    if denylist is not None and not denylist.is_file():
        raise AnalysisError("Hash list missing")
    rows = inventory(root, network, traces, read_list(denylist))
    if history is not None:
        if history.resolve().is_relative_to(root):
            raise AnalysisError("Keep script history outside the capture")
        remember(history, rows)
    report = {
        "schema_version": SCHEMA_VERSION,
        "mode": "offline-analysis",
        "input_manifest": manifest,
        "findings": findings,
        "automation_probes": probes,
        "automation_mentions": mentions,
        "page_flags": flags,
        "scripts": rows,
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
                "source_sha256": script.source_sha256 if script.source_complete else None,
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
    for row in report.get("scripts", []):
        label = html.escape(row["classification"])
        reason = html.escape(row["reason"])
        digest = row["sha256"] or "No complete digest"
        entries.append(
            f"<article><h2>{label}</h2><p>{reason}</p><code>{digest}</code>"
            f"<p>{html.escape(row['url'])}</p></article>"
        )
    for item in report["findings"]:
        evidence = "".join(f"<li>{html.escape(v)}</li>" for v in item["evidence"])
        entries.append(
            f"<article><h2>{html.escape(item['detector'])}</h2>"
            f"<p><b>{html.escape(item['status'])}</b> · "
            f"confidence {html.escape(item['confidence'])}</p>"
            + (
                f"<p>Read: {html.escape(', '.join(item['automation_probes']))}</p>"
                if item.get("automation_probes")
                else ""
            )
            + f"<ul>{evidence}</ul></article>"
        )
    return (
        "<!doctype html><html lang='en'><meta charset='utf-8'><title>Peach evidence report</title><style>body{max-width:960px;margin:3rem auto;font:16px/1.5 system-ui;background:#f6f7fb;color:#172034}article{background:white;padding:1rem 1.5rem;border-radius:1rem;margin:1rem 0;border:1px solid #dce1ed}h1{color:#15234a}</style><h1>Offline acquisition evidence</h1><p>Script names and recorded execution are not vendor verdicts. This report makes no claim of undetectability.</p>"
        + "".join(entries)
        + "</html>"
    )


def _family(manifest: dict) -> str:
    engine = str((manifest.get("engine") or {}).get("family", manifest.get("family", "unknown")))
    if engine.startswith(("firefox", "webdriver-bidi")):
        return "firefox"
    return "chromium" if engine.startswith("chromium") else engine


def _requests(root: Path) -> dict:
    """A capture's requests by 'METHOD url'. The last one wins where a URL repeats."""
    try:
        network = json.loads((root / "network.json").read_text())
    except (OSError, ValueError):
        return {}
    if not isinstance(network, list):
        return {}
    return {
        f"{record.get('method') or 'GET'} {record.get('url', '')}": record
        for record in network
        if isinstance(record, dict)
    }


def _body(record: dict):
    return (record.get("body") or {}).get("sha256")


def _cookies(requests: dict) -> set:
    names = set()
    for record in requests.values():
        names |= set(record.get("cookies_sent") or []) | set(record.get("cookies_set") or [])
        for hop in record.get("redirects") or []:
            names |= set(hop.get("cookies_set") or [])
    return names


def _title(root: Path):
    try:
        return json.loads((root / "page.json").read_text()).get("title")
    except (OSError, ValueError, AttributeError):
        return None


def runs(directory: Path):
    """Every run in a captures directory: what it visited, when, and how it ended."""
    root = directory.expanduser().resolve()
    if not root.is_dir():
        raise AnalysisError(f"No such directory: {root}")
    listed = []
    for path in sorted(root.iterdir()):
        if not path.name.startswith("run-") or path.is_symlink() or not path.is_dir():
            continue
        entry = {"run": path.name, "path": str(path), "status": "incomplete"}
        manifest_path = path / "manifest.json"
        if manifest_path.is_file():
            try:
                manifest = json.loads(manifest_path.read_text())
                inventory = json.loads((path / "artifacts.json").read_text())
                engine = manifest.get("engine") or {}
                sealed = datetime.fromtimestamp(manifest_path.stat().st_mtime, UTC)
                entry.update(
                    status=str(manifest.get("status", "unknown")),
                    mode=manifest.get("mode"),
                    target=manifest.get("target"),
                    family=engine.get("family"),
                    browser_version=engine.get("browser_version"),
                    started_at=manifest.get("started_at"),
                    sealed_at=sealed.isoformat(timespec="seconds").replace("+00:00", "Z"),
                    files=len(inventory),
                    bytes=sum(item["bytes"] for item in inventory),
                )
                if manifest.get("failure"):
                    entry["failure"] = manifest["failure"].get("message")
            except (OSError, ValueError, TypeError, KeyError, AttributeError):
                entry["status"] = "unreadable"
        listed.append(entry)
    listed.sort(key=lambda entry: (entry.get("sealed_at") or "", entry["run"]))
    return {"directory": str(root), "count": len(listed), "runs": listed}


def compare(left: Path, right: Path, output: Path | None = None):
    left_root, a = load_capture(left)
    right_root, b = load_capture(right)
    left_family_name, right_family_name = _family(a), _family(b)
    left_requests, right_requests = _requests(left_root), _requests(right_root)
    shared = sorted(set(left_requests) & set(right_requests))
    left_cookies, right_cookies = _cookies(left_requests), _cookies(right_requests)
    result = {
        "schema_version": SCHEMA_VERSION,
        "left_capture": str(left_root),
        "right_capture": str(right_root),
        "engine_family_mismatch": left_family_name != right_family_name,
        "status": {"left": a.get("status"), "right": b.get("status")},
        "title": {"left": _title(left_root), "right": _title(right_root)},
        # Requests are matched by method and exact URL.
        "requests": {
            "left": len(left_requests),
            "right": len(right_requests),
            "only_left": sorted(set(left_requests) - set(right_requests)),
            "only_right": sorted(set(right_requests) - set(left_requests)),
            "status_changed": [
                {
                    "request": key,
                    "left": left_requests[key].get("status"),
                    "right": right_requests[key].get("status"),
                }
                for key in shared
                if left_requests[key].get("status") != right_requests[key].get("status")
            ],
            "body_changed": [
                key
                for key in shared
                if _body(left_requests[key]) != _body(right_requests[key])
            ],
        },
        "cookies": {
            "only_left": sorted(left_cookies - right_cookies),
            "only_right": sorted(right_cookies - left_cookies),
        },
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
