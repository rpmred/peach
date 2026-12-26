from __future__ import annotations

import asyncio
import os
import shutil
from pathlib import Path

from .cdp import BrowserProcess, wait_discovery
from .errors import EngineUnavailable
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


async def capture_chromium(recipe, target: str, thumbnail=None):
    binary = chromium_executable(recipe)
    if binary is None:
        raise EngineUnavailable("Use an installed Chrome executable via browser_executable")
    store = Store(Path(recipe.output).resolve(), new_run_id())
    with store.failing_as({"mode": "client", "target": target, "engine": {"family": "chromium"}}):
        return await _visit(recipe, target, thumbnail, binary, store)


async def _visit(recipe, target, thumbnail, binary, store):
    with scratch("peach-profile-") as profile:
        # Port 0: the browser binds a free port itself, so nothing can take it in between.
        process = BrowserProcess(binary, Path(profile), 0, headed=False)
        await process.start()
        try:
            endpoint = await wait_discovery(0, process, STARTUP_SECONDS)
            async with asyncio.timeout(
                recipe.budget.dwell_seconds + max(40, recipe.budget.command_seconds * 4)
            ):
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
        finally:
            await process.close()
    store.finish(
        {
            "mode": "client",
            "status": "blocked" if result["blocked"] else "captured",
            "target": target,
            "engine": {"family": "chromium"},
            "result": result,
        }
    )
    return {"capture": str(store.directory), "family": "chromium", "result": result}


async def execute_recipe(path: Path, thumbnail: bool = False):
    recipe = load_recipe(path)
    outputs = []
    shown = None
    if recipe.engine_family == "firefox":
        if thumbnail:
            raise EngineUnavailable("--thumbnail works with Chromium only")
        if not recipe.browser_executable:
            raise EngineUnavailable(
                "Firefox BiDi requires an explicit Firefox executable; no installed Firefox detected"
            )
        from .bidi import capture_binary

        for target in recipe.visits or [recipe.target]:
            outputs.append(
                {
                    "capture": await capture_binary(
                        Path(recipe.browser_executable).resolve(), recipe, target
                    ),
                    "family": "firefox",
                }
            )
    elif thumbnail:
        async with Thumbnail() as window:
            for target in recipe.visits or [recipe.target]:
                outputs.append(await capture_chromium(recipe, target, window))
        shown = window.shown
    else:
        for target in recipe.visits or [recipe.target]:
            outputs.append(await capture_chromium(recipe, target))
    result = {"captures": outputs, "count": len(outputs), "authorized_recipe": path.name}
    if shown is not None:
        result["thumbnail_frames_shown"] = shown
    return result
