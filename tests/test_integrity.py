import json

import pytest

from peach.analysis import analyze, load_capture
from peach.errors import AnalysisError
from peach.models import new_run_id
from peach.storage import Store


@pytest.fixture
def capture(tmp_path):
    store = Store(tmp_path, new_run_id())
    store.json("network.json", [])
    store.bytes("traces/native.log", b'$1:"http\\://lab.test/a.js":navigator.userAgent\n!1\n')
    store.finish({"mode": "scan", "status": "captured", "engine": {"family": "chromium"}})
    return store.directory


def rewrite_inventory(capture, change):
    inventory = json.loads((capture / "artifacts.json").read_text())
    (capture / "artifacts.json").write_text(json.dumps(change(inventory)))


def test_a_sealed_capture_verifies(capture):
    assert load_capture(capture)[1]["status"] == "captured"


def test_a_file_added_after_sealing_is_refused(capture):
    (capture / "traces" / "added.log").write_text(
        '$9:"http\\://lab.test/b.js":x\n!9\ng1:Navigator:webdriver\n'
    )
    with pytest.raises(AnalysisError, match="not in the sealed inventory: traces/added.log"):
        analyze(capture)


def test_an_artifact_replaced_by_a_link_is_refused(capture, tmp_path):
    outside = tmp_path / "outside.log"
    outside.write_bytes((capture / "traces/native.log").read_bytes())
    (capture / "traces/native.log").unlink()
    (capture / "traces/native.log").symlink_to(outside)
    with pytest.raises(AnalysisError, match="symlink"):
        load_capture(capture)


def test_a_linked_directory_is_refused(capture, tmp_path):
    (capture / "traces").rename(tmp_path / "moved")
    (capture / "traces").symlink_to(tmp_path / "moved", target_is_directory=True)
    with pytest.raises(AnalysisError, match="symlink"):
        load_capture(capture)


@pytest.mark.parametrize(
    "change",
    [
        lambda inventory: [*inventory, 7],
        lambda inventory: [*inventory, {"path": 7, "bytes": 0, "sha256": ""}],
        lambda inventory: [*inventory, inventory[0]],
        lambda inventory: [item for item in inventory if item["path"] != "manifest.json"],
        lambda inventory: {"files": inventory},
    ],
)
def test_a_malformed_inventory_is_an_analysis_error(capture, change):
    rewrite_inventory(capture, change)
    with pytest.raises(AnalysisError):
        load_capture(capture)


def test_a_missing_inventory_is_an_analysis_error(capture):
    (capture / "artifacts.json").unlink()
    with pytest.raises(AnalysisError, match="inventory"):
        load_capture(capture)


def test_finder_metadata_is_not_tampering(capture):
    (capture / ".DS_Store").write_bytes(b"\x00\x00\x00\x01Bud1")
    assert load_capture(capture)[1]["status"] == "captured"


def test_sealing_inventories_files_however_they_got_there(tmp_path):
    import hashlib

    store = Store(tmp_path, new_run_id())
    store.bytes("bodies/a.bin", b"written through the store")
    (store.directory / "traces").mkdir()
    (store.directory / "traces" / "direct.log").write_bytes(b"written beside it")
    store.finish({"mode": "scan", "status": "captured"})
    inventory = {
        item["path"]: item for item in json.loads((store.directory / "artifacts.json").read_text())
    }
    assert set(inventory) == {"bodies/a.bin", "traces/direct.log", "manifest.json"}
    for relative, item in inventory.items():
        data = (store.directory / relative).read_bytes()
        assert (item["sha256"], item["bytes"]) == (hashlib.sha256(data).hexdigest(), len(data))
    assert load_capture(store.directory)[1]["status"] == "captured"


def test_a_file_that_changed_size_before_sealing_is_hashed_as_it_is(tmp_path):
    store = Store(tmp_path, new_run_id())
    target = store.bytes("page.html", b"<title>short</title>")
    target.write_bytes(b"<title>longer than it was</title>")
    store.finish({"mode": "client", "status": "captured"})
    assert load_capture(store.directory)[1]["status"] == "captured"
