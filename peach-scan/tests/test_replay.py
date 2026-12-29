import json
import threading
import urllib.error
import urllib.request
from pathlib import Path

import pytest

from peach.cli import main
from peach.client import chromium_executable, execute_recipe
from peach.lab import serve
from peach.models import new_run_id
from peach.replay import Replay
from peach.storage import Store


def test_lookup_answers_from_the_capture_and_only_from_it(tmp_path):
    store = Store(tmp_path, new_run_id())
    body = store.body(b"console.log(1)", "application/javascript")
    hop = {"url": "http://site.test/old", "status": 301, "location": "http://site.test/a.js"}
    headers = {"content-type": "application/javascript", "content-length": "999", "server": "x"}
    store.json(
        "network.json",
        [
            {
                "url": "http://site.test/a.js",
                "method": "GET",
                "status": 200,
                "body": body,
                "response_headers": headers,
                "redirects": [hop],
            },
            {"url": "http://site.test/never-answered", "method": "GET", "status": 0},
            {"url": "http://site.test/api", "method": "POST", "status": 204},
        ],
    )
    store.finish({"mode": "client", "status": "captured"})
    replay = Replay(store.directory)
    kept = [
        {"name": "content-type", "value": "application/javascript"},
        {"name": "server", "value": "x"},
    ]
    assert replay.lookup("GET", "http://site.test/a.js") == (200, kept, b"console.log(1)")
    assert replay.lookup("GET", "http://site.test/old") == (
        301,
        [{"name": "location", "value": "http://site.test/a.js"}],
        b"",
    )
    assert replay.lookup("POST", "http://site.test/api") == (204, [], b"")
    assert replay.lookup("GET", "http://site.test/api") is None
    assert replay.lookup("GET", "http://site.test/never-answered") is None
    assert replay.lookup("GET", "http://elsewhere.test/") is None
    assert replay.summary() == {
        "served": 3,
        "missed": [
            "http://site.test/api",
            "http://site.test/never-answered",
            "http://elsewhere.test/",
        ],
    }
    assert replay.source()["capture"] == str(store.directory)


@pytest.fixture
def captured(tmp_path):
    """A real visit to the lab through its redirect, after which the lab is shut down."""
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    import asyncio

    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    origin = f"http://127.0.0.1:{server.server_address[1]}"

    def recipe(path):
        file = tmp_path / "recipe.json"
        file.write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": True,
                    "target": f"{origin}{path}",
                    "allow_hosts": ["127.0.0.1"],
                    "allow_local": True,
                    "screenshot": False,
                    "output": str(tmp_path / "captures"),
                    "budget": {"dwell_seconds": 1.0},
                }
            )
        )
        return file

    try:
        result = asyncio.run(execute_recipe(recipe("/redirect")))
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    with pytest.raises(urllib.error.URLError):
        urllib.request.urlopen(origin, timeout=2)
    return {"origin": origin, "recipe": recipe, "capture": Path(result["captures"][0]["capture"])}


def load(capture, name):
    return json.loads((capture / name).read_text())


def test_a_capture_replays_with_the_site_gone(captured, capsys):
    original = captured["capture"]
    assert main(["client", str(captured["recipe"]("/redirect")), "--replay", str(original)]) == 0
    result = json.loads(capsys.readouterr().out)
    visit = result["captures"][0]
    replayed = Path(visit["capture"])
    manifest = load(replayed, "manifest.json")
    assert manifest["replayed_from"]["capture"] == str(original)
    assert load(replayed, "page.json")["title"] == load(original, "page.json")["title"]

    def summary(capture):
        return {
            f"{item['method']} {item['url']}": (item["status"], (item["body"] or {}).get("sha256"))
            for item in load(capture, "network.json")
        }

    before, after = summary(original), summary(replayed)
    details = (visit["result"], load(replayed, "capture-warnings.json"), after)
    assert set(after) == set(before), details
    assert visit["result"]["replay"]["missed"] == [], details
    assert visit["result"]["replay"]["served"] >= 5, details
    assert {key: status for key, (status, _) in after.items()} == {
        key: status for key, (status, _) in before.items()
    }
    script = f"GET {captured['origin']}/collectors/passive.js"
    assert after[script] == before[script] and after[script][1]
    document = next(i for i in load(replayed, "network.json") if i["resource_type"] == "Document")
    assert [hop["url"] for hop in document["redirects"]] == [f"{captured['origin']}/redirect"]
    methods = [entry["method"] for entry in load(replayed, "cdp-commands.json")]
    assert "Fetch.enable" in methods and "Fetch.fulfillRequest" in methods
    assert methods.index("Fetch.enable") < methods.index("Page.navigate")


def test_a_page_the_capture_does_not_hold_is_refused_not_fetched(captured, capsys):
    target = captured["recipe"]("/lab/collector-clean.html")
    assert main(["client", str(target), "--replay", str(captured["capture"])]) == 2
    output = capsys.readouterr()
    result = json.loads(output.out)
    assert (result["count"], result["failed"]) == (0, 1)
    assert "ERR_BLOCKED_BY_CLIENT" in result["captures"][0]["message"]


def test_replay_needs_a_sound_capture(tmp_path, capsys):
    recipe = tmp_path / "recipe.json"
    recipe.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": "http://127.0.0.1:1/",
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
            }
        )
    )
    assert main(["client", str(recipe), "--replay", str(tmp_path / "missing")]) == 2
    assert json.loads(capsys.readouterr().err)["failure"] == "AnalysisError"
