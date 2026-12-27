import pytest

from peach.analysis import analyze, extract_evidence
from peach.errors import AnalysisError
from peach.intelligence import remember
from peach.models import new_run_id
from peach.replay import Replay
from peach.storage import Store
from peach.vv8 import Script


def test_vendor_status_needs_independent_script_evidence():
    url = "https://shop.test/normal.js"
    ordinary = Script(1, url, None, "a" * 64, True, 1, active_lines=[1])
    record = dict(url=url, status=200, resource_type="Script", cookies_set=["datadome"])
    (found,) = extract_evidence([record], [ordinary])
    assert found["status"] == "present" and found["source_hashes"] == []
    vendor = "https://js.hcaptcha.com/api.js"
    base = dict(url=vendor, status=200, resource_type="Script")
    for change in (
        {"status": 404},
        {"status": 206},
        {"error": "failed"},
        {"resource_type": "Image"},
        {"url": url + "?next=hcaptcha.com"},
        {"url": "https://fakehcaptcha.com/api.js"},
    ):
        assert extract_evidence([{**base, **change}], []) == []
    truncated = Script(2, vendor, None, "b" * 64, False, 1, active_lines=[1])
    (found,) = extract_evidence([], [truncated])
    assert found["status"] == "executed" and found["source_hashes"] == []


def test_history_is_minimal_opt_in_and_counts_sessions(tmp_path):
    store = Store(tmp_path, new_run_id())
    body = store.body(b"document.cookie; fetch('/api')", "text/javascript")
    url = "https://shop.test/ui.js?private=SECRET"
    store.json(
        "network.json",
        [
            dict(url=url, status=200, resource_type="Script", body=body),
            dict(
                url="https://other.test/",
                method="POST",
                status=403,
                initiator={"type": "script", "url": url},
            ),
        ],
    )
    store.finish({"mode": "client", "status": "captured"})
    history = tmp_path / "memory"
    result = analyze(store.directory)
    assert result["access_outcome"] == "not-inferred"
    (row,) = result["scripts"]
    assert row["classification"] == "review" and row["initiated_requests"] == 1
    assert "cross-host-post" in row["indicators"] and "sightings" not in row
    hashes = tmp_path / "known.txt"
    hashes.write_text(body["sha256"])
    for count in (1, 2):
        (row,) = analyze(store.directory, history=history, denylist=hashes)["scripts"]
        assert row["classification"] == "known-malicious"
        assert row["sightings"] == count
    for private in (b"SECRET", b"shop.test", b"document.cookie"):
        assert private not in (history / "scripts.sqlite3").read_bytes()
    remember(history, [], clear=True)
    assert analyze(store.directory, history=history)["scripts"][0]["sightings"] == 1


def test_document_denial_and_incomplete_body(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json(
        "network.json",
        [
            dict(url="https://shop.test/", main_document=True, status=429),
            dict(
                url="https://shop.test/ui.js",
                resource_type="Script",
                status=200,
                body_fallback=True,
                body=store.body(b"partial"),
            ),
        ],
    )
    store.finish({"mode": "client", "status": "blocked"})
    report = analyze(store.directory)
    assert report["access_outcome"] == "explicit-denial"
    assert report["scripts"][0]["sha256"] is None


def test_referenced_body_must_belong_to_capture(tmp_path):
    store = Store(tmp_path, new_run_id())
    url = "https://shop.test/beacon"
    store.json(
        "network.json", [dict(url=url, method="POST", status=200, body={"path": "../outside.json"})]
    )
    store.finish({"mode": "client", "status": "captured"})
    with pytest.raises(AnalysisError):
        analyze(store.directory)
    with pytest.raises(AnalysisError):
        Replay(store.directory).lookup("POST", url)
