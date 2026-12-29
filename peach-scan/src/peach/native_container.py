"""Native VisibleV8 job, headed by explicit Xvfb/Openbox preconditions."""

from __future__ import annotations

import asyncio
import json
import os
from pathlib import Path

from .cdp import BrowserProcess, wait_discovery
from .models import Budget, new_run_id
from .network import capture
from .storage import Store


async def main() -> None:
    config = json.loads(Path("/work/job.json").read_text())
    if config.get("version") != 1 or not config.get("authorized"):
        raise RuntimeError("Prepared authorized scanner job required")
    budget = Budget(**config["budget"])
    browser_path = Path(config["executable"])
    if not browser_path.is_file():
        raise RuntimeError("Native VisibleV8 executable unavailable")
    if not Path("/tmp/.X11-unix/X99").exists():
        raise RuntimeError("Native headed scanner needs Xvfb :99")
    profile = Path("/work/profile")
    profile.mkdir(exist_ok=True)
    store = Store(Path("/work") / "engine", new_run_id())
    browser = BrowserProcess(browser_path, profile, 9222, headed=True, native=True)
    await browser.start()
    try:
        endpoint = await wait_discovery(9222, browser, budget.command_seconds)
        try:
            async with asyncio.timeout(budget.dwell_seconds + 90):
                result = await capture(
                    endpoint,
                    config["target"],
                    store,
                    config["allow_hosts"],
                    config["allow_local"],
                    budget,
                    config["screenshot"],
                    client=False,
                )
        finally:
            await browser.close()
    finally:
        if browser.process and browser.process.returncode is None:
            await browser.close()
    if config.get("policy_only"):
        # A robots.txt was read. No page ran, so there is no trace to require.
        store.finish(
            {
                "mode": "scan",
                "status": "blocked" if result["blocked"] else "captured",
                "target": config["target"],
                "policy_only": True,
            }
        )
        return
    all_logs = []
    for directory in (Path("/work/output"), Path("/work/traces")):
        if directory.is_dir():
            all_logs.extend(directory.rglob("*"))
    logs = []
    total_log_bytes = 0
    for log in all_logs:
        if not log.is_file() or log.is_symlink() or log.suffix not in {".log", ".txt"}:
            raise RuntimeError("Untrusted native job output file")
        total_log_bytes += log.stat().st_size
        if total_log_bytes > budget.max_trace_bytes:
            raise RuntimeError("Native trace aggregate byte budget exceeded")
        logs.append(log)
    if not logs:
        raise RuntimeError(
            "No visibleV8 native trace files were produced; refusing generic Chrome scan"
        )
    for log in logs:
        # Preserve per-isolate filenames, not guessed semantic coverage.
        store.bytes(f"traces/{log.name}", log.read_bytes())
    store.json(
        "native-provenance.json",
        {
            "family": "chromium",
            "native_instrumentation": True,
            "trace_file_names": [file.name for file in logs],
            "display": "Xvfb:99 1920x1080x24+openbox",
            "image_digest": os.environ.get("PEACH_IMAGE_DIGEST", ""),
            "runtime_modules": ["Page", "Network", "DOM"],
            "Runtime_or_Debugger_enabled": False,
        },
    )
    store.finish(
        {
            "mode": "scan",
            "target": config["target"],
            "status": "blocked" if result["blocked"] else "captured",
            "engine": {
                "family": "chromium",
                "visiblev8": True,
                "image_digest": os.environ.get("PEACH_IMAGE_DIGEST", ""),
            },
            "capture_result": result,
        }
    )


if __name__ == "__main__":
    asyncio.run(main())
