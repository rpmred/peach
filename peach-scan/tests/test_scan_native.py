"""A real scan: VisibleV8 Chromium in Docker, visiting the lab, traced by the engine itself.

Runs only where PEACH_VV8_IMAGE names an image built from peach-scan/docker/Dockerfile and pulled by
digest, on a native x86_64 Linux Docker daemon. test.yml builds one on GitHub's runner.
"""

import hashlib
import json
import os
import threading
from pathlib import Path

import pytest

from peach.cdp import FORBIDDEN
from peach.cli import main
from peach.lab import serve
from peach.vv8 import TraceReader

IMAGE = os.environ.get("PEACH_VV8_IMAGE", "")
pytestmark = pytest.mark.skipif(not IMAGE, reason="PEACH_VV8_IMAGE is not set")


@pytest.fixture(scope="module")
def scanned(tmp_path_factory):
    work = tmp_path_factory.mktemp("scan")
    # On every interface: the container reaches the lab through the Docker bridge.
    server = serve(host="0.0.0.0", port=0)  # noqa: S104
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    os.environ["PEACH_ALLOW_CONTAINER_LOCAL"] = "1"
    try:
        yield {"port": server.server_address[1], "work": work}
    finally:
        os.environ.pop("PEACH_ALLOW_CONTAINER_LOCAL", None)
        server.shutdown()
        server.server_close()
        thread.join()


def run(capsys, *arguments):
    status = main(list(arguments))
    output = capsys.readouterr()
    assert status == 0, output.err
    return json.loads(output.out)


def test_doctor_accepts_the_engine(capsys):
    report = run(capsys, "doctor", "--engine-image", IMAGE)
    engine = report["native_engine"]
    assert engine["image_digest"] == IMAGE and engine["emulation"] is False
    assert engine["daemon_architecture"] in {"x86_64", "amd64"}


def test_a_scan_of_the_lab_is_traced_by_the_engine(scanned, capsys):
    target = f"http://127.0.0.1:{scanned['port']}/"
    result = run(
        capsys,
        "scan",
        target,
        "--engine-image",
        IMAGE,
        "--authorized",
        "--allow-local",
        "--dwell-seconds",
        "5",
        "--output",
        str(scanned["work"] / "captures"),
    )
    assert result["status"] == "captured"
    assert result["engine"]["native_log_count"] >= 1
    capture = Path(result["capture"])

    commands = json.loads((capture / "cdp-commands.json").read_text())
    assert commands and not any(item["method"] in FORBIDDEN for item in commands)
    page = json.loads((capture / "page.json").read_text())
    assert page["title"] == "Authorized measurement lab" and page["webdriver"] is None
    network = json.loads((capture / "network.json").read_text())
    script = next(item for item in network if item["url"].endswith("/collectors/passive.js"))
    assert script["status"] == 200 and script["body"]["bytes"] > 0

    report = run(capsys, "analyze", str(capture), "--output", str(scanned["work"] / "report"))
    details = {key: report[key] for key in ("warnings", "native_trace_records", "isolate_ids")}
    # What the engine really wrote: the first records of each kind, for a failure message.
    samples = {}
    for log in sorted((capture / "traces").iterdir()):
        for line in log.read_text(errors="replace").splitlines():
            kept = samples.setdefault(line[:1], [])
            if len(kept) < 4:
                kept.append(line[:160])
    details["samples"] = samples
    details["trace_files"] = [log.name for log in (capture / "traces").iterdir()]
    print("ENGINE-WROTE " + json.dumps(details)[:12000])
    assert report["native_trace_coverage"] is True, details
    assert report["isolate_ids"], details
    assert report["host_operation_count"] > 0, details
    # The page runs eval and new Function: each is traced as a child of the page's script.
    page_url = f"http://host.docker.internal:{scanned['port']}/"
    assert {item["loader_url"] for item in report["dynamic_scripts"]} == {page_url}, details
    assert len(report["dynamic_scripts"]) >= 2, details
    # lab/passive.js reads navigator.userAgent and navigator.webdriver. The engine saw both,
    # and the source it recorded is byte for byte the response the capture stored.
    scripts = [
        item for log in sorted((capture / "traces").iterdir()) for item in TraceReader().read(log)
    ]
    passive = next(item for item in scripts if item.url.endswith("/collectors/passive.js"))
    read = {operation.fields[-1] for operation in passive.operations if operation.kind == "g"}
    assert {'"userAgent"', '"webdriver"'} <= read, read
    lab_source = (Path(__file__).parents[1] / "lab/passive.js").read_bytes()
    assert passive.source_complete, details
    assert passive.source_sha256 == hashlib.sha256(lab_source).hexdigest(), details
    assert passive.source_sha256 == script["body"]["sha256"], details
    unhandled = [item for item in report["warnings"] if item.get("kind") == "native-format-unhandled"]
    assert len(unhandled) < 20, unhandled[:5]


def test_robots_can_be_read_through_the_engine(scanned):
    from peach.engine import NativeDocker
    from peach.scanner import engine_robots

    origin = f"http://host.docker.internal:{scanned['port']}"
    engine, hosts = NativeDocker(IMAGE), ["host.docker.internal"]
    assert engine_robots(engine, f"{origin}/private/report", hosts, lab=True) == {
        "allowed": False,
        "status": 200,
        "url": f"{origin}/robots.txt",
        "fetched_by": "engine",
    }
    assert engine_robots(engine, f"{origin}/public", hosts, lab=True)["allowed"] is True
