"""Native VisibleV8 Docker scanning, strict preflight, and immutable import."""

from __future__ import annotations

import hashlib
import json
import os
import subprocess
import urllib.error
import urllib.robotparser
import urllib.request
from pathlib import Path
from urllib.parse import urlsplit

from . import SCHEMA_VERSION
from .engine import NativeDocker
from .errors import ConfigurationError, EngineUnavailable
from .models import Budget, new_run_id
from .storage import Store, scratch

FORBIDDEN_COMMANDS = {
    "Runtime.enable",
    "Debugger.enable",
    "Runtime.evaluate",
    "Page.addScriptToEvaluateOnNewDocument",
}


def check_robots(url: str):
    """One permission-bearing robots lookup per scan, not another crawl task."""
    origin = urlsplit(url)
    policy_url = origin._replace(path="/robots.txt", query="", fragment="").geturl()
    request = urllib.request.Request(policy_url, headers={"User-Agent": "PeachResearchBrowser/0.1"})
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            data = response.read(65_537)
        if len(data) > 65_536:
            raise ConfigurationError("Robots document exceeds the authorization check limit")
    except urllib.error.HTTPError as error:
        return {"allowed": error.code in {404, 410}, "status": error.code, "url": policy_url}
    except urllib.error.URLError as error:
        raise ConfigurationError(
            "Robots policy was inaccessible; authorization cannot be inferred"
        ) from error
    except (OSError, ValueError) as error:
        raise ConfigurationError(
            f"Could not resolve target robots policy: {type(error).__name__}"
        ) from error
    parser = urllib.robotparser.RobotFileParser()
    parser.parse(data.decode("utf-8", errors="replace").splitlines())
    return {
        "allowed": bool(parser.can_fetch("PeachResearchBrowser/0.1", url)),
        "status": 200,
        "url": policy_url,
    }


def execute(options, image: str, context: str = ""):
    options.validate()
    context = context or os.getenv("PEACH_DOCKER_CONTEXT", "")
    engine = NativeDocker(image, context)
    provenance = engine.preflight()
    requested = options.target
    origin = urlsplit(requested)
    lab = options.allow_local and origin.hostname in {"127.0.0.1", "localhost", "::1"}
    robots = {"allowed": True, "lab_exception": True} if lab else check_robots(requested)
    if not robots["allowed"]:
        raise ConfigurationError("Robots policy disallows this target")
    if lab:
        if context or os.getenv("PEACH_ALLOW_CONTAINER_LOCAL") != "1":
            raise ConfigurationError(
                "Loopback container capture requires local Docker and PEACH_ALLOW_CONTAINER_LOCAL=1"
            )
        target = origin._replace(
            netloc=f"host.docker.internal:{origin.port or (443 if origin.scheme == 'https' else 80)}"
        ).geturl()
        hostnames = [*options.allow_hosts, "host.docker.internal"]
    else:
        target = requested
        hostnames = options.allow_hosts
    # The container writes here as another user, so some of it may not be removable.
    with scratch("peach-vv8-job-") as directory:
        root = Path(directory)
        for child in ("engine", "output", "traces", "profile"):
            (root / child).mkdir(mode=0o777)
        root.chmod(0o777)
        (root / "profile").chmod(0o777)
        budget = {name: getattr(options.budget, name) for name in Budget.__dataclass_fields__}
        (root / "job.json").write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": options.authorized,
                    "target": target,
                    "allow_hosts": hostnames,
                    "allow_local": options.allow_local,
                    "budget": budget,
                    "screenshot": options.screenshot,
                    "executable": "/opt/chromium.org/chromium/chrome",
                }
            )
        )
        command = engine.arguments(root, lab)
        limit = options.budget.dwell_seconds + 180
        try:
            completed = subprocess.run(command, timeout=limit, check=False)
        except subprocess.TimeoutExpired as error:
            raise EngineUnavailable(
                f"Native scanner container did not finish within {limit:g} seconds"
            ) from error
        if completed.returncode:
            raise EngineUnavailable(
                f"Native scanner container returned exit status {completed.returncode}"
            )
        source = engine_directory(root)
        internal_store = Store(options.output, new_run_id())
        with internal_store.failing_as({"mode": "scan", "target": requested}):
            copied = import_bundle(source, internal_store, options.budget)
            native_manifest = json.loads((source / "manifest.json").read_text())
    native_manifest["native_engine"] = {
        **provenance,
        "robots": robots,
        "native_log_count": copied["native_log_count"],
        "residual_detection_surfaces": [
            "VV8 C++ patch metadata",
            "headed Linux/GPU context",
            "CDP control channel",
            "TLS/network/hardware/history",
            "navigation cadence",
        ],
    }
    internal_store.finish(native_manifest)
    return {
        "capture": str(internal_store.directory),
        "mode": "scan",
        "status": native_manifest["status"],
        "engine": native_manifest["native_engine"],
    }


def engine_directory(root: Path):
    if (root / "engine" / "manifest.json").is_file():
        return root / "engine"
    candidates = [entry for entry in (root / "engine").iterdir() if entry.is_dir()]
    if len(candidates) != 1:
        raise EngineUnavailable("Native job must contain exactly one capture directory")
    return candidates[0]


def import_bundle(root: Path, destination: Store, budget: Budget):
    starter = root / "manifest.json"
    if not starter.is_file() or starter.is_symlink() or starter.stat().st_size > 1_048_576:
        raise EngineUnavailable("Native artifact manifest missing or unbounded")
    manifest = json.loads(starter.read_text())
    if (
        manifest.get("schema_version") != SCHEMA_VERSION
        or manifest.get("mode") != "scan"
        or manifest.get("status") not in {"captured", "blocked"}
    ):
        raise EngineUnavailable("Native artifact manifest does not describe a scan")
    inventory = json.loads((root / "artifacts.json").read_text())
    if not isinstance(inventory, list) or len(inventory) > 1000:
        raise EngineUnavailable("Native artifact inventory missing or too large")
    paths = set()
    native_logs = 0
    native_bytes = 0
    total = 0
    data_file = root / "cdp-commands.json"
    if not data_file.is_file() or data_file.stat().st_size > 2_097_152:
        raise EngineUnavailable("Unbounded/invalid native command log")
    for entry in inventory:
        if not isinstance(entry, dict) or set(entry) != {"path", "sha256", "bytes"}:
            raise EngineUnavailable("Malformed sealed artifact entity")
        relative = entry["path"]
        file = Path(relative)
        if file.is_absolute() or ".." in file.parts or relative in paths:
            raise EngineUnavailable("Untrusted or duplicated native artifact path")
        paths.add(relative)
        if entry["bytes"] > budget.max_trace_bytes:
            raise EngineUnavailable("Native trace forces import budget exhaustion")
        candidate = root / relative
        if candidate.is_symlink() or not candidate.is_file():
            raise EngineUnavailable("Native artifact is missing or symlinked")
        data = candidate.read_bytes()
        if len(data) != entry["bytes"] or hashlib.sha256(data).hexdigest() != entry["sha256"]:
            raise EngineUnavailable("Capture hash mismatch")
        is_body = relative.startswith("bodies/") and len(file.parts) == 2
        is_trace = (
            relative.startswith("traces/")
            and file.suffix in {".log", ".txt"}
            and len(file.parts) >= 2
        )
        exact = relative in {
            "page.html",
            "page.png",
            "page.json",
            "network.json",
            "har.json",
            "capture-warnings.json",
            "cdp-commands.json",
            "native-provenance.json",
        }
        if relative == "manifest.json":
            # Checked against the inventory above, then written afresh when this import
            # is sealed. The container's own inventory always lists it.
            continue
        if not (is_trace or exact) and not is_body:
            raise EngineUnavailable(f"Unexpected file in native capture: {relative[:200]}")
        if is_body and len(data) > budget.max_body_bytes:
            raise EngineUnavailable("Individual captured response exceeds byte budget")
        if is_trace:
            native_logs += 1
            native_bytes += len(data)
            if native_bytes > budget.max_trace_bytes:
                raise EngineUnavailable("Combined native trace data exceeds budget")
        total += len(data)
        if total > budget.max_total_bytes + budget.max_trace_bytes:
            raise EngineUnavailable("Native bundle exceeds aggregate budget")
        destination.bytes(relative, data)
    for needed in (
        "network.json",
        "page.json",
        "cdp-commands.json",
        "native-provenance.json",
        "page.html",
    ):
        if needed not in paths:
            raise EngineUnavailable(f"Native output lacks required {needed}")
    if not native_logs:
        raise EngineUnavailable("Refusing native-scanner output with no VV8 trace evidence")
    commands = json.loads((root / "cdp-commands.json").read_text())
    if any(item.get("method") in FORBIDDEN_COMMANDS for item in commands if isinstance(item, dict)):
        raise EngineUnavailable(
            "Forbidden browser runtime instrument appears in native command audit"
        )
    return {"native_log_count": native_logs, "artifact_files": len(paths), "bytes_returned": total}
