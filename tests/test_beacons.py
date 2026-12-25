import hashlib
import json

from peach.analysis import analyze
from peach.beacons import candidate_payloads, sensor_summary
from peach.models import new_run_id
from peach.storage import Store


def test_beacon_is_read_from_captured_request_body_artifact(tmp_path):
    body = json.dumps(
        {
            "schema": "peach.lab.sensor.v1",
            "tampered": False,
            "tamperSignals": [],
            "cleanRealmWebdriver": False,
            "fingerprintStage": {"executed": True, "workerResult": {"cores": 18}},
            "inbandHookEventsObserved": 0,
            "inbandHookTargetsObserved": [],
            "inbandHookObservedMainNavigatorWebdriver": False,
        }
    ).encode()
    store = Store(tmp_path, new_run_id())
    artifact = store.body(body, "application/json")
    store.json(
        "network.json",
        [
            {
                "url": "http://127.0.0.1/lab/beacon",
                "method": "POST",
                "status": 200,
                "request_body": artifact,
            }
        ],
    )
    store.finish({"mode": "client", "status": "captured", "engine": {"family": "chromium"}})
    payloads = candidate_payloads(
        json.loads((store.directory / "network.json").read_text()), store.directory
    )
    assert payloads[0]["body_sha256"] == hashlib.sha256(body).hexdigest()
    summary = sensor_summary(payloads)[0]
    assert summary["tampered"] is False
    assert summary["fingerprint_executed"] is True
    assert summary["worker_probe_present"] is True
    report = analyze(store.directory)
    assert report["sensor"][0]["fingerprint_executed"] is True
    assert report["host_operation_count"] == 0
