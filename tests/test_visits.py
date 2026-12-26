import json
import socket
import threading
from pathlib import Path

import pytest

from peach.cli import main
from peach.client import chromium_executable
from peach.lab import serve


@pytest.fixture
def recipe(tmp_path):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    with socket.socket() as unused:
        unused.bind(("127.0.0.1", 0))
        closed = f"http://127.0.0.1:{unused.getsockname()[1]}/"
    lab = f"http://127.0.0.1:{server.server_address[1]}/"

    def write(visits, **extra):
        path = tmp_path / "recipe.json"
        path.write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": True,
                    "target": lab,
                    "visits": [{"closed": closed, "lab": lab}[visit] for visit in visits],
                    "allow_hosts": ["127.0.0.1"],
                    "allow_local": True,
                    "screenshot": False,
                    "output": str(tmp_path / "captures"),
                    "budget": {"dwell_seconds": 0.5},
                    **extra,
                }
            )
        )
        return path

    write.closed, write.lab = closed, lab
    yield write
    server.shutdown()
    server.server_close()
    thread.join()


def test_one_failed_visit_does_not_discard_the_others(recipe, capsys):
    assert main(["client", str(recipe(["closed", "lab"]))]) == 2
    output = capsys.readouterr()
    result = json.loads(output.out)
    assert (result["count"], result["failed"]) == (1, 1)
    failed, captured = result["captures"]
    assert failed["target"] == recipe.closed
    assert failed["failure"] == "CDPError" and "ERR_CONNECTION_REFUSED" in failed["message"]
    assert json.loads((Path(failed["capture"]) / "manifest.json").read_text())["status"] == "failed"
    assert captured["target"] == recipe.lab
    assert json.loads((Path(captured["capture"]) / "manifest.json").read_text())["status"] == (
        "captured"
    )
    assert json.loads(output.err.strip().splitlines()[-1])["failure"] == "CDPError"


def test_a_recipe_whose_visits_all_succeed_exits_zero(recipe, capsys):
    assert main(["client", str(recipe(["lab"]))]) == 0
    result = json.loads(capsys.readouterr().out)
    assert (result["count"], result["failed"]) == (1, 0)
