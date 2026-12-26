import hashlib
import json

import pytest

from peach import SCHEMA_VERSION
from peach.errors import EngineUnavailable
from peach.models import Budget, new_run_id
from peach.scanner import import_bundle
from peach.storage import Store


def native_dir(tmp):
    root = tmp / "engine"
    root.mkdir()
    (root / "traces").mkdir()
    text = "$1:http\\://vendor.test/collector.js:navigator.userAgent\n!s1\ng0:navigator:webdriver\n"
    (root / "traces" / "a.log").write_text(text)
    (root / "network.json").write_text("[]")
    (root / "page.json").write_text("{}")
    (root / "cdp-commands.json").write_text(json.dumps([]))
    (root / "page.html").write_text("<!doctype html><html></html>")
    (root / "native-provenance.json").write_text("{}")
    index = []
    for path in sorted(root.rglob("*")):
        if path.is_file():
            data = path.read_bytes()
            name = str(path.relative_to(root))
            index.append(
                {"path": name, "sha256": hashlib.sha256(data).hexdigest(), "bytes": len(data)}
            )
    (root / "artifacts.json").write_text(json.dumps(index))
    (root / "manifest.json").write_text(
        json.dumps({"schema_version": SCHEMA_VERSION, "mode": "scan", "status": "captured"})
    )
    return root


def test_trusted_native_bundle_integrity(tmp_path):
    src = native_dir(tmp_path)
    dest = Store(tmp_path / new_run_id()) if False else Store(tmp_path, new_run_id())
    import_bundle(src, dest, Budget())
    assert (dest.directory / "traces/a.log").is_file()


def test_native_bundle_forbidden_runtime_gate(tmp_path):
    src = native_dir(tmp_path)
    (src / "cdp-commands.json").write_text(
        json.dumps([{"method": "Runtime.enable", "success": True}])
    )
    artifact = src / "artifacts.json"
    index = json.loads(artifact.read_text())
    for record in index:
        if record["path"] == "cdp-commands.json":
            record.update(
                {
                    "bytes": (src / "cdp-commands.json").stat().st_size,
                    "sha256": hashlib.sha256((src / "cdp-commands.json").read_bytes()).hexdigest(),
                }
            )
    artifact.write_text(json.dumps(index))
    with pytest.raises(EngineUnavailable):
        import_bundle(src, Store(tmp_path, new_run_id()), Budget())


def test_body_manifest_integrity(tmp_path):
    root = tmp_path / "native_bundle"
    root.mkdir()
    output = Store(root, new_run_id())
    output.json("network.json", [])
    output.finish({"mode": "scan", "status": "captured"})
    from peach.analysis import load_capture

    assert load_capture(output.directory)[1]["mode"] == "scan"


def test_a_refused_bundle_leaves_a_failed_run(tmp_path):
    src = native_dir(tmp_path)
    (src / "traces" / "a.log").write_text("changed after sealing")
    dest = Store(tmp_path, new_run_id())
    with pytest.raises(EngineUnavailable), dest.failing_as({"mode": "scan"}):
        import_bundle(src, dest, Budget())
    manifest = json.loads((dest.directory / "manifest.json").read_text())
    assert manifest["status"] == "failed"
    assert manifest["failure"]["type"] == "EngineUnavailable"
