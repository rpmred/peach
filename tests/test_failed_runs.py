import json
import socket
from pathlib import Path

import pytest

from peach.analysis import analyze
from peach.client import capture_chromium, chromium_executable
from peach.errors import AnalysisError, CDPError
from peach.models import Budget, ClientRecipe, new_run_id
from peach.storage import Store


def test_a_failed_run_is_sealed_as_failed_and_refused_by_analysis(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.bytes("page.html", b"<title>half</title>")
    store.fail({"mode": "client", "target": "http://127.0.0.1/"}, CDPError("net::ERR_FAILED"))
    manifest = json.loads((store.directory / "manifest.json").read_text())
    assert manifest["status"] == "failed"
    assert manifest["failure"] == {"type": "CDPError", "message": "net::ERR_FAILED"}
    with pytest.raises(AnalysisError, match="failed.*net::ERR_FAILED"):
        analyze(store.directory)


def test_sealing_a_failure_never_replaces_a_finished_capture(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.finish({"mode": "client", "status": "captured"})
    store.fail({"mode": "client"}, CDPError("late"))
    assert json.loads((store.directory / "manifest.json").read_text())["status"] == "captured"


async def test_a_visit_that_cannot_load_leaves_a_failed_run_not_a_bare_directory(tmp_path):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    with socket.socket() as unused:
        unused.bind(("127.0.0.1", 0))
        target = f"http://127.0.0.1:{unused.getsockname()[1]}/"
    recipe = ClientRecipe(
        version=1,
        authorized=True,
        target=target,
        allow_hosts=["127.0.0.1"],
        allow_local=True,
        screenshot=False,
        output=str(tmp_path / "captures"),
        budget=Budget(dwell_seconds=0.2),
    )
    with pytest.raises(CDPError, match="ERR_CONNECTION_REFUSED"):
        await capture_chromium(recipe, target)
    (run,) = Path(recipe.output).iterdir()
    manifest = json.loads((run / "manifest.json").read_text())
    assert manifest["status"] == "failed"
    assert manifest["target"] == target
    assert "ERR_CONNECTION_REFUSED" in manifest["failure"]["message"]
    with pytest.raises(AnalysisError, match="failed"):
        analyze(run)
