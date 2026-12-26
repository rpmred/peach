from __future__ import annotations

import asyncio
import os
import shutil
from contextlib import asynccontextmanager
from datetime import UTC, datetime
from pathlib import Path

from . import __version__
from .cdp import BrowserProcess, version, wait_discovery
from .errors import CDPError, ConfigurationError, EngineUnavailable, PeachError
from .models import load_recipe, new_run_id
from .network import capture
from .storage import Store, scratch
from .thumbnail import Thumbnail

# A first launch can take far longer than any single browser command.
STARTUP_SECONDS = 60


def chromium_executable(recipe):
    explicit = recipe.browser_executable or os.getenv("PEACH_CHROMIUM", "")
    if explicit:
        path = Path(explicit).expanduser()
        if not path.is_file():
            raise EngineUnavailable("Requested browser executable not present")
        return path.resolve()
    choices = [
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/Applications/Chromium.app/Contents/MacOS/Chromium",
        shutil.which("chromium"),
        shutil.which("google-chrome"),
    ]
    return next((Path(item) for item in choices if item and Path(item).is_file()), None)


def utc_now() -> str:
    return datetime.now(UTC).isoformat(timespec="milliseconds").replace("+00:00", "Z")


def visit_limit(budget) -> float:
    """Seconds one visit may take once its browser is ready."""
    return budget.dwell_seconds + max(40, budget.command_seconds * 4)


@asynccontextmanager
async def deadline(seconds: float):
    """asyncio.timeout that says what ran out; a bare TimeoutError has no message."""
    try:
        async with asyncio.timeout(seconds):
            yield
    except TimeoutError as error:
        raise CDPError(f"Visit exceeded its overall limit of {seconds:g} seconds") from error


async def capture_chromium(recipe, target: str, thumbnail=None, replay=None, robots=None):
    binary = chromium_executable(recipe)
    if binary is None:
        raise EngineUnavailable("Use an installed Chrome executable via browser_executable")
    store = Store(Path(recipe.output).resolve(), new_run_id())
    with store.failing_as({"mode": "client", "target": target, "engine": {"family": "chromium"}}):
        return await _visit(recipe, target, thumbnail, binary, store, replay, robots)


async def _visit(recipe, target, thumbnail, binary, store, replay=None, robots=None):
    with scratch("peach-profile-") as profile:
        # Port 0: the browser binds a free port itself, so nothing can take it in between.
        process = BrowserProcess(binary, Path(profile), 0, headed=False)
        await process.start()
        try:
            endpoint = await wait_discovery(0, process, STARTUP_SECONDS)
            try:
                browser = await asyncio.to_thread(version, process.port)
            except (OSError, ValueError):
                browser = {}  # Recorded as unknown; the visit does not depend on it.
            started_at = utc_now()
            async with deadline(visit_limit(recipe.budget)):
                result = await capture(
                    endpoint,
                    target,
                    store,
                    recipe.allow_hosts,
                    recipe.allow_local,
                    recipe.budget,
                    recipe.screenshot,
                    client=True,
                    thumbnail=thumbnail,
                    replay=replay,
                )
                page = __import__("json").loads((store.directory / "page.json").read_text())
                store.json("window.json", page)
                store.json(
                    "engine.json",
                    {
                        "family": "chromium",
                        "driver": "raw-cdp",
                        "visiblev8": False,
                        "browser_executable": str(binary),
                        **browser,
                        "system_headless_disclosed": True,
                        "Runtime_evaluation_dwell_boundary_after_collection": True,
                        "webdriver_after_dwell": page.get("webdriver"),
                        "fingerprint_substitution": [],
                        "residual_surfaces": [
                            "Chrome release/hardware behavior",
                            "TLS/transport/network reputation",
                            "protocol channel",
                            "headless browser context",
                        ],
                    },
                )
                finished_at = utc_now()
        finally:
            await process.close()
    store.finish(
        {
            "mode": "client",
            "status": "blocked" if result["blocked"] else "captured",
            "target": target,
            "engine": {"family": "chromium", **browser},
            "result": result,
            "started_at": started_at,
            "finished_at": finished_at,
            "peach_version": __version__,
            # Present only when they apply: a replayed visit asked the site nothing.
            **({"replayed_from": replay.source()} if replay else {}),
            **({"robots": robots} if robots else {}),
        }
    )
    return {"capture": str(store.directory), "family": "chromium", "result": result}


async def _attempt(visit, target: str, family: str, robots: bool = False) -> dict:
    """One visit. Its failure is its own result and does not stop the visits after it."""
    try:
        policy = None
        if robots:
            from .scanner import check_robots

            policy = await asyncio.to_thread(check_robots, target)
            if not policy["allowed"]:
                raise ConfigurationError(f"robots.txt disallows this target: {policy['url']}")
        return {"target": target, **await visit(target, policy)}
    # KeyError and ValueError are a reply from the browser that was not as expected.
    except (PeachError, OSError, KeyError, ValueError) as failure:
        record = {
            "target": target,
            "family": family,
            "failure": type(failure).__name__,
            "message": str(failure),
        }
        if run := getattr(failure, "run_directory", None):
            record["capture"] = run
        return record


async def execute_recipe(path: Path, thumbnail: bool = False, replay: Path | None = None):
    recipe = load_recipe(path)
    targets = recipe.visits or [recipe.target]
    shown = None
    source = None
    if replay is not None:
        if recipe.engine_family == "firefox":
            raise EngineUnavailable("--replay works with Chromium only")
        from .replay import Replay

        source = Replay(replay)
    # A replayed visit asks the site nothing, so there is no policy to consult.
    robots = recipe.robots and source is None
    if recipe.engine_family == "firefox":
        if thumbnail:
            raise EngineUnavailable("--thumbnail works with Chromium only")
        if not recipe.browser_executable:
            raise EngineUnavailable(
                "Firefox BiDi requires an explicit Firefox executable; no installed Firefox detected"
            )
        from .bidi import capture_binary

        binary = Path(recipe.browser_executable).resolve()

        async def firefox(target, policy):
            return {"capture": await capture_binary(binary, recipe, target), "family": "firefox"}

        outputs = [await _attempt(firefox, target, "firefox", robots) for target in targets]
    elif thumbnail:
        async with Thumbnail() as window:

            async def watched(target, policy):
                return await capture_chromium(recipe, target, window, source, policy)

            outputs = [
                await _attempt(watched, target, "chromium", robots) for target in targets
            ]
        shown = window.shown
    else:

        async def chromium(target, policy):
            return await capture_chromium(recipe, target, None, source, policy)

        outputs = [await _attempt(chromium, target, "chromium", robots) for target in targets]
    failed = sum(1 for item in outputs if "failure" in item)
    result = {
        "captures": outputs,
        "count": len(outputs) - failed,
        "failed": failed,
        "authorized_recipe": path.name,
    }
    if shown is not None:
        result["thumbnail_frames_shown"] = shown
    return result
