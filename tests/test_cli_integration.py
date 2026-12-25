import json
import threading
from pathlib import Path

import pytest

from peach.analysis import analyze, compare
from peach.bidi import capture_binary
from peach.client import execute_recipe
from peach.errors import EngineUnavailable
from peach.lab import serve
from peach.models import Budget, ClientRecipe

CHROME = Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")


@pytest.mark.asyncio
async def test_public_recipe_to_sealed_capture(tmp_path):
    if not CHROME.is_file():
        pytest.skip("Explicit installed Chrome is required for the real loopback test")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    recipe_path = tmp_path / "recipe.json"
    recipe_path.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": f"http://127.0.0.1:{server.server_address[1]}/",
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
                "screenshot": False,
                "browser_executable": str(CHROME),
                "output": str(tmp_path / "captures"),
                "budget": {"dwell_seconds": 0.5, "command_seconds": 5},
            }
        )
    )
    try:
        result = await execute_recipe(recipe_path)
        capture = result["captures"][0]["capture"]
        manifest = json.loads((Path(capture) / "manifest.json").read_text())
        assert manifest["engine"]["family"] == "chromium"
        report = analyze(Path(capture), tmp_path / "report")
        assert (tmp_path / "report" / "analysis.html").is_file()
        assert report["native_trace_coverage"] is False
        assert not any(
            item.get("method") == "Runtime.enable"
            for item in json.loads((capture and Path(capture) / "cdp-commands.json").read_text())
        )
    finally:
        server.shutdown()
        server.server_close()
        thread.join()


@pytest.mark.asyncio
async def test_firefox_requires_a_real_direct_bidi_executable(tmp_path):
    recipe = ClientRecipe(
        version=1,
        authorized=True,
        target="http://127.0.0.1/",
        allow_hosts=["127.0.0.1"],
        allow_local=True,
        screenshot=False,
        output=str(tmp_path),
        budget=Budget(dwell_seconds=0.1),
    )
    with pytest.raises(EngineUnavailable):
        await capture_binary(tmp_path / "missing-firefox", recipe, recipe.target)


def test_engine_comparison(tmp_path):
    from peach.models import new_run_id
    from peach.storage import Store

    outputs = []
    for family in ("chromium", "firefox"):
        store = Store(tmp_path, new_run_id())
        store.json("network.json", [])
        store.finish({"mode": "client", "status": "captured", "engine": {"family": family}})
        outputs.append(store.directory)
    assert compare(outputs[0], outputs[1])["engine_family_mismatch"]
    assert not compare(outputs[0], outputs[0])["engine_family_mismatch"]
