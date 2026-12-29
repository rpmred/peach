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


def test_operation_counts_by_origin_and_by_what_they_touch(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json("network.json", [])
    store.bytes(
        "traces/native.log",
        (
            '~0x1\n@"http\\://a.test/":tok\n$1:"http\\://a.test/a.js":x\n!1\n'
            + 'c1:{HTMLCanvasElement}:"toDataURL"\n' * 3
            + 'g2:{Navigator}:"userAgent"\n'
            + '~0x2\n@"http\\://b.test/":tok\n$1:"http\\://b.test/w.js":y\n!1\n'
            + 'g3:{WorkerNavigator}:"hardwareConcurrency"\n' * 2
            + "$2:1:z\n!2\ng4:{Navigator}:\"webdriver\"\n"
        ).encode(),
    )
    store.finish({"mode": "scan", "status": "captured", "engine": {"family": "chromium"}})
    report = analyze(store.directory)
    assert report["host_operation_count"] == 7
    assert report["host_operations_by_origin"] == {"http://a.test/": 4, "http://b.test/": 3}
    assert report["fingerprint_operations_observed"] == {
        "to_data_url": 3,
        "worker_hardware_concurrency": 2,
    }
    assert [item["loader_url"] for item in report["dynamic_scripts"]] == ["http://b.test/w.js"]
