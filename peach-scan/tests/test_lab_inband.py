import asyncio
import json
import socket
import threading
from pathlib import Path

import pytest

from peach.analysis import analyze, differential
from peach.cdp import BrowserProcess, wait_discovery
from peach.errors import CDPError
from peach.lab import serve
from peach.models import Budget, new_run_id
from peach.network import capture
from peach.storage import Store

CHROME = Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")


def _server():
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    return server, thread


async def _capture_page(server, page_name, tmp_path):
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        cdp_port = probe.getsockname()[1]
    leaf = page_name.rsplit("/", 1)[-1].replace(".", "-")
    profile = tmp_path / f"profile-{leaf}"
    profile.mkdir()
    browser = BrowserProcess(CHROME, profile, cdp_port)
    await browser.start()
    try:
        endpoint = await wait_discovery(cdp_port, browser, 10)
        store = Store(tmp_path / "captures", new_run_id())
        budget = Budget(dwell_seconds=2.0, command_seconds=5)
        async with asyncio.timeout(30):
            await capture(
                endpoint,
                f"http://127.0.0.1:{server.server_address[1]}{page_name}",
                store,
                ["127.0.0.1"],
                True,
                budget,
                False,
                client=True,
            )
        store.finish(
            {
                "mode": "client",
                "status": "captured",
                "target": page_name,
                "engine": {"family": "chromium"},
            }
        )
        return store.directory
    finally:
        await browser.close()


@pytest.mark.asyncio
async def test_clean_and_hooked_lab_controls_have_ground_truth_beacons(tmp_path):
    if not CHROME.is_file():
        pytest.skip("Explicit installed Chrome is required")
    server, thread = _server()
    try:
        clean = await _capture_page(server, "/lab/collector-clean.html", tmp_path)
        hooked = await _capture_page(server, "/lab/collector-inband-hooked.html", tmp_path)
        clean_har = json.loads((clean / "har.json").read_text())
        hooked_har = json.loads((hooked / "har.json").read_text())
        clean_posts = [
            json.loads(entry["request"]["postData"]["text"])
            for entry in clean_har["log"]["entries"]
            if entry["request"]["method"] == "POST"
        ]
        hooked_posts = [
            json.loads(entry["request"]["postData"]["text"])
            for entry in hooked_har["log"]["entries"]
            if entry["request"]["method"] == "POST"
        ]
        assert clean_posts and clean_posts[0]["tampered"] is False
        assert hooked_posts and hooked_posts[0]["tampered"] is True
        clean_report = analyze(clean)
        hooked_report = analyze(hooked)
        assert clean_report["sensor"], "clean sensor beacon was not captured"
        assert hooked_report["sensor"], "hooked sensor beacon was not captured"
        clean_sensor = clean_report["sensor"][0]
        hooked_sensor = hooked_report["sensor"][0]
        assert clean_sensor["tampered"] is False
        assert clean_sensor["tamperSignals"] == []
        assert clean_sensor["fingerprint_executed"] is True
        assert clean_sensor["worker_probe_present"] is True
        assert hooked_sensor["tampered"] is True
        assert "unexpected_getter_name:get" in hooked_sensor["tamperSignals"]
        assert "cross_realm_tostring_non_native_ua_getter" in hooked_sensor["tamperSignals"]
        assert "cross_realm_tostring_cloaked_function_tostring" in hooked_sensor["tamperSignals"]
        assert "wrapper_script_leaked_in_error_stack" in hooked_sensor["tamperSignals"]
        assert hooked_sensor["fingerprint_executed"] is False
        assert hooked_sensor["inband_hook_observed_main_navigator_webdriver"] is False
        assert "call:Document.prototype.createElement" in hooked_sensor["inband_hook_targets"]
        assert "get:Navigator.prototype.webdriver" not in hooked_sensor["inband_hook_targets"]
        report = differential(clean, hooked)
        assert report["clean_baseline_detected"] is True
        assert report["hooked_early_bailout_detected"] is True
        assert report["left_sensor"]["tamper_signals"] == []
        assert report["right_sensor"]["tamper_signals"]
    finally:
        server.shutdown()
        server.server_close()
        thread.join()


def test_fixture_order_and_hook_are_self_contained():
    from pathlib import Path as P

    root = P(__file__).parents[1] / "tests/fixtures/lab_inband_tamper"
    clean = (root / "collector-clean.html").read_text()
    hooked = (root / "collector-inband-hooked.html").read_text()
    sensor = (root / "lab-sensor.js").read_text()
    hook = (root / "inband-aspect-hook.js").read_text()
    assert clean.count("/lab/lab-sensor.js") == 1
    assert hooked.count("/lab/lab-sensor.js") == 1
    assert hooked.index("inband-aspect-hook.js") < hooked.index("lab-sensor.js")
    assert "inband-aspect-hook" not in clean
    assert "@hyperion" not in hook and "require(" not in hook
    assert "cross_realm_tostring_cloaked_function_tostring" in sensor
    assert "earlyBailout" in sensor


def test_synthetic_native_multicontext_evidence_for_clean_and_hooked(tmp_path):
    """Native-trace evidence distinguishes main-realm, iframe and Worker isolates
    and shows the hooked sensor stops before Canvas.toDataURL."""
    from peach.analysis import analyze
    from peach.models import new_run_id
    from peach.storage import Store

    def make(mode):
        store = Store(tmp_path, new_run_id())
        store.json("network.json", [])
        store.json("page.json", {"title": mode})
        traces = store.directory / "traces"
        traces.mkdir()
        log = traces / "native.log"
        body = (
            "~0x100\n"
            '@"http\\://127.0.0.1/lab/collector-%s.html":tok\n'
            '$1:"http\\://127.0.0.1/lab/lab-sensor.js":self.navigator.userAgent\n'
            "!1\n"
            "g1:Navigator:userAgent\n"
            "c2:HTMLCanvasElement:toDataURL\n"
            "~0x200\n"
            '@"about\\:blank":tok\n'
            '$1:"about\\:blank":self.navigator.webdriver\n'
            "!1\n"
            "~0x300\n"
            '@"blob\\:http\\://127.0.0.1/worker":tok\n'
            '$1:"blob\\:http\\://127.0.0.1/worker":self.navigator.platform\n'
            "!1\n"
            "g1:WorkerNavigator:hardwareConcurrency\n"
        ) % mode
        if mode == "inband-hooked":
            body = body.replace("c2:HTMLCanvasElement:toDataURL\n", "").replace(
                "g1:WorkerNavigator:hardwareConcurrency\n", ""
            )
        log.write_text(body)
        store.finish({"mode": "scan", "status": "captured", "engine": {"family": "chromium"}})
        return store.directory

    clean = analyze(make("clean"))
    hooked = analyze(make("inband-hooked"))
    assert clean["native_trace_coverage"] is True
    assert len(clean["isolate_ids"]) == 3
    assert len(clean["origin_values"]) == 3
    assert clean["host_operation_count"] >= 3
    assert hooked["host_operation_count"] < clean["host_operation_count"]
    assert clean["host_operations_by_origin"] != hooked["host_operations_by_origin"]
