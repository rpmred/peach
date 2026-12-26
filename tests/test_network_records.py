"""What a capture records about each request, from the browser's own network events."""

import json
from dataclasses import asdict
from pathlib import Path

import pytest

from peach.client import chromium_executable, execute_recipe
from peach.lab import serve
from peach.models import Budget
from peach.network import Network


def events(*pairs):
    network = Network(Budget(), ["site.test"], False)
    for method, params in pairs:
        network.event({"method": f"Network.{method}", "params": params})
    return network


def sent(identity="1", url="http://site.test/", kind="Document", **extra):
    request = {"url": url, "method": "GET", "headers": {"User-Agent": "UA"}}
    return ("requestWillBeSent", {"requestId": identity, "type": kind, "request": request, **extra})


def test_headers_are_recorded_and_cookie_values_are_not():
    network = events(
        (
            "requestWillBeSentExtraInfo",
            {"requestId": "1", "headers": {"Cookie": "sid=SECRET1; _abck=SECRET2", "Host": "site.test"}},
        ),
        sent(),
        (
            "responseReceived",
            {"requestId": "1", "response": {"status": 200, "headers": {"Server": "nginx"}}},
        ),
        (
            "responseReceivedExtraInfo",
            {
                "requestId": "1",
                "statusCode": 200,
                "headers": {
                    "Set-Cookie": "datadome=SECRET3; Path=/\n__cf_bm=SECRET4; HttpOnly",
                    "Authorization": "Bearer SECRET5",
                    "X-Trace": "abc",
                },
            },
        ),
    )
    record = network.requests["1"]
    assert record.request_headers == {"user-agent": "UA", "host": "site.test"}
    assert record.cookies_sent == ["_abck", "sid"]
    assert record.response_headers == {
        "server": "nginx",
        "authorization": "[redacted]",
        "x-trace": "abc",
    }
    assert record.cookies_set == ["__cf_bm", "datadome"]
    assert "SECRET" not in json.dumps(asdict(record))


@pytest.fixture(scope="module")
def lab_capture(tmp_path_factory):
    """One real visit to the lab through its redirect, shared by the tests below."""
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    import asyncio
    import threading

    tmp_path = tmp_path_factory.mktemp("records")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    origin = f"http://127.0.0.1:{server.server_address[1]}"
    recipe = tmp_path / "recipe.json"
    recipe.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": f"{origin}/redirect",
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
                "screenshot": False,
                "output": str(tmp_path / "captures"),
                "budget": {"dwell_seconds": 1.0},
            }
        )
    )
    try:
        result = asyncio.run(execute_recipe(recipe))
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    capture = Path(result["captures"][0]["capture"])
    records = json.loads((capture / "network.json").read_text())
    return {"origin": origin, "capture": capture, "records": records}


def record_for(lab_capture, path):
    return next(item for item in lab_capture["records"] if item["url"].endswith(path))


def test_a_real_visit_records_the_headers_the_lab_sent(lab_capture):
    script = record_for(lab_capture, "/collectors/passive.js")
    assert script["response_headers"]["content-type"] == "application/javascript"
    assert script["response_headers"]["server"].startswith("PeachLoopback/1")
    assert script["request_headers"]["referer"] == f"{lab_capture['origin']}/"
    assert "user-agent" in script["request_headers"]
    # passive.js sets a cookie, so the request it then makes carries it: name only.
    api = record_for(lab_capture, "/api")
    assert api["cookies_sent"] == ["lab_local"]
    assert "cookie" not in api["request_headers"]
    assert "lab_local=1" not in (lab_capture["capture"] / "network.json").read_text()
