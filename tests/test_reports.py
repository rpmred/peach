import pytest

from peach.analysis import analyze, compare
from peach.errors import AnalysisError
from peach.models import new_run_id
from peach.storage import Store


def make_capture(tmp_path, family="chromium", suffix=None):
    store = Store(tmp_path, new_run_id())
    store.json(
        "network.json",
        [
            {
                "url": "https://challenges.cloudflare.com/turnstile/v0/api.js",
                "status": 200,
                "resource_type": "Script",
            }
        ],
    )
    store.json("page.json", {"title": "report"})
    traces = store.directory / "traces"
    traces.mkdir()
    (traces / "one.log").write_text(
        '$1:https\\://challenges.cloudflare.com/turnstile/v0/api.js:navigator.userAgent\n!s1\ng0:navigator:userAgent\n$2:1:eval("document.cookie")\n!s2\n'
    )
    store.finish({"mode": "scan", "status": "captured", "engine": {"family": family}})
    return store.directory


def test_dynamic_loader_hash_and_recursive_trace_reader(tmp_path):
    root = make_capture(tmp_path)
    report = analyze(root)
    assert report["dynamic_scripts"][0]["loader_url"].startswith(
        "https://challenges.cloudflare.com"
    )
    assert report["dynamic_scripts"][0]["source_sha256"]
    assert report["dynamic_scripts"][0]["parent_chain"] == [1]


def test_changed_bytes_refused(tmp_path):
    root = make_capture(tmp_path)
    (root / "network.json").write_text("[]")
    with pytest.raises(AnalysisError):
        analyze(root)


def test_unknown_family_not_defaulted_to_chromium(tmp_path):
    left = make_capture(tmp_path, "chromium")
    right = make_capture(tmp_path, "future-engine")
    assert compare(left, right)["right_engine"] == "future-engine"
