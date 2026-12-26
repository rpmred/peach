import json
import threading
from pathlib import Path

import pytest

from peach.cli import main
from peach.client import chromium_executable
from peach.lab import serve


@pytest.fixture
def lab(tmp_path):
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    origin = f"http://127.0.0.1:{server.server_address[1]}"

    def recipe(*paths, **extra):
        file = tmp_path / "recipe.json"
        file.write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": True,
                    "target": f"{origin}{paths[0]}",
                    "visits": [f"{origin}{path}" for path in paths],
                    "allow_hosts": ["127.0.0.1"],
                    "allow_local": True,
                    "screenshot": False,
                    "output": str(tmp_path / "captures"),
                    "budget": {"dwell_seconds": 0.5},
                    **extra,
                }
            )
        )
        return file

    recipe.origin = origin
    yield recipe
    server.shutdown()
    server.server_close()
    thread.join()


def test_a_disallowed_target_is_not_visited(lab, tmp_path, capsys):
    assert main(["client", str(lab("/private/report", robots=True))]) == 2
    result = json.loads(capsys.readouterr().out)
    assert (result["count"], result["failed"]) == (0, 1)
    visit = result["captures"][0]
    assert visit["failure"] == "ConfigurationError"
    assert visit["message"] == f"robots.txt disallows this target: {lab.origin}/robots.txt"
    # Refused before a browser was started or a run directory made.
    assert not (tmp_path / "captures").exists()


def test_robots_is_only_consulted_when_the_recipe_asks(lab, capsys):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    assert main(["client", str(lab("/private/report", "/", robots=True))]) == 2
    result = json.loads(capsys.readouterr().out)
    assert (result["count"], result["failed"]) == (1, 1)
    allowed = result["captures"][1]
    manifest = json.loads((Path(allowed["capture"]) / "manifest.json").read_text())
    assert manifest["robots"] == {"allowed": True, "status": 200, "url": f"{lab.origin}/robots.txt"}

    assert main(["client", str(lab("/private/report"))]) == 0
    unasked = json.loads(capsys.readouterr().out)
    manifest = json.loads((Path(unasked["captures"][0]["capture"]) / "manifest.json").read_text())
    assert "robots" not in manifest


def test_robots_must_be_a_boolean(lab, capsys):
    assert main(["client", str(lab("/", robots="yes"))]) == 2
    assert "robots must be a boolean" in capsys.readouterr().err


def test_the_policy_address_drops_the_query_and_fragment(lab):
    from peach.scanner import check_robots

    policy = check_robots(f"{lab.origin}/private/report?id=7#top")
    assert policy == {"allowed": False, "status": 200, "url": f"{lab.origin}/robots.txt"}
    assert check_robots(f"{lab.origin}/public")["allowed"] is True
