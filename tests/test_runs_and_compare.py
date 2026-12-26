import json

from peach.analysis import compare, runs
from peach.cli import main
from peach.errors import CDPError
from peach.models import new_run_id
from peach.storage import Store


def capture(parent, records, title="Shop", **manifest):
    store = Store(parent, new_run_id())
    store.json("network.json", records)
    store.json("page.json", {"title": title})
    store.finish(
        {"mode": "client", "status": "captured", "engine": {"family": "chromium"}, **manifest}
    )
    return store.directory


def request(url, status=200, sha="a", **extra):
    return {"url": url, "method": "GET", "status": status, "body": {"sha256": sha}, **extra}


def test_runs_lists_finished_failed_and_unfinished_runs(tmp_path, capsys):
    engine = {"family": "chromium", "browser_version": "Chrome/159.0.1.2"}
    done = capture(
        tmp_path,
        [request("https://shop.test/")],
        target="https://shop.test/",
        engine=engine,
        started_at="2026-12-26T08:00:00.000Z",
    )
    failed = Store(tmp_path, new_run_id())
    failed.fail({"mode": "client", "target": "https://down.test/"}, CDPError("net::ERR_FAILED"))
    unfinished = Store(tmp_path, new_run_id())
    (tmp_path / "notes.txt").write_text("not a run")
    assert main(["runs", str(tmp_path)]) == 0
    listing = json.loads(capsys.readouterr().out)
    assert listing["count"] == 3 and listing == runs(tmp_path)
    found = {entry["run"]: entry for entry in listing["runs"]}
    finished = found[done.name]
    assert finished["status"] == "captured" and finished["target"] == "https://shop.test/"
    assert finished["family"] == "chromium" and finished["browser_version"] == "Chrome/159.0.1.2"
    assert finished["started_at"] == "2026-12-26T08:00:00.000Z"
    inventory = json.loads((done / "artifacts.json").read_text())
    assert finished["files"] == len(inventory) == 3
    assert finished["bytes"] == sum(item["bytes"] for item in inventory)
    assert found[failed.directory.name]["status"] == "failed"
    assert found[failed.directory.name]["failure"] == "net::ERR_FAILED"
    assert found[unfinished.directory.name] == {
        "run": unfinished.directory.name,
        "path": str(unfinished.directory),
        "status": "incomplete",
    }


def test_runs_refuses_a_directory_that_is_not_there(tmp_path, capsys):
    assert main(["runs", str(tmp_path / "missing")]) == 2
    assert json.loads(capsys.readouterr().err)["failure"] == "AnalysisError"


def test_compare_says_what_differs_between_two_captures(tmp_path):
    left = capture(
        tmp_path,
        [
            request("https://shop.test/", cookies_set=["session"]),
            request("https://shop.test/app.js", sha="one"),
            request("https://shop.test/api", status=200),
            request("https://shop.test/only-before"),
        ],
    )
    hop = {"url": "https://shop.test/", "status": 302, "cookies_set": ["_px3"]}
    right = capture(
        tmp_path,
        [
            request("https://shop.test/", cookies_set=["session"]),
            request("https://shop.test/app.js", sha="two"),
            request("https://shop.test/api", status=403),
            request("https://shop.test/challenge", redirects=[hop]),
        ],
        title="Access denied",
        status="blocked",
    )
    result = compare(left, right)
    assert result["engine_family_mismatch"] is False
    assert result["status"] == {"left": "captured", "right": "blocked"}
    assert result["title"] == {"left": "Shop", "right": "Access denied"}
    assert result["requests"] == {
        "left": 4,
        "right": 4,
        "only_left": ["GET https://shop.test/only-before"],
        "only_right": ["GET https://shop.test/challenge"],
        "status_changed": [{"request": "GET https://shop.test/api", "left": 200, "right": 403}],
        "body_changed": ["GET https://shop.test/app.js"],
    }
    assert result["cookies"] == {"only_left": [], "only_right": ["_px3"]}


def test_comparing_a_capture_with_itself_finds_nothing(tmp_path):
    same = capture(tmp_path, [request("https://shop.test/")])
    result = compare(same, same)
    assert result["requests"]["only_left"] == result["requests"]["only_right"] == []
    assert result["requests"]["status_changed"] == result["requests"]["body_changed"] == []


def test_compare_still_works_on_a_capture_with_no_page_or_network_file(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.finish({"mode": "client", "status": "captured", "engine": {"family": "firefox"}})
    result = compare(store.directory, store.directory)
    assert result["title"] == {"left": None, "right": None}
    assert result["requests"]["left"] == 0
