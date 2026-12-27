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
            {"requestId": "1", "headers": {"Cookie": "sid=SECRET1; _abck=SECRET2", "Host": "h"}},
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
    assert record.request_headers == {"user-agent": "UA", "host": "h"}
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


def test_each_redirect_hop_is_kept_with_what_it_set():
    hop = {
        "url": "http://site.test/",
        "status": 302,
        "headers": {"Location": "http://site.test/challenge"},
    }
    network = events(
        sent(),
        (
            "responseReceivedExtraInfo",
            {"requestId": "1", "statusCode": 302, "headers": {"Set-Cookie": "_px3=SECRET; Path=/"}},
        ),
        sent(url="http://site.test/challenge", redirectResponse=hop),
        ("responseReceived", {"requestId": "1", "response": {"status": 403, "headers": {}}}),
    )
    record = network.requests["1"]
    assert (record.url, record.status) == ("http://site.test/challenge", 403)
    assert record.redirects == [
        {
            "url": "http://site.test/",
            "status": 302,
            "location": "http://site.test/challenge",
            "cookies_set": ["_px3"],
        }
    ]
    assert record.cookies_set == []


def test_a_real_redirect_is_recorded(lab_capture):
    document = next(item for item in lab_capture["records"] if item["resource_type"] == "Document")
    origin = lab_capture["origin"]
    assert document["url"] == f"{origin}/" and document["status"] == 200
    assert document["redirects"] == [
        {"url": f"{origin}/redirect", "status": 302, "location": f"{origin}/", "cookies_set": []}
    ]
    assert "location" not in document["response_headers"]
    assert document["response_headers"]["content-type"].startswith("text/html")


def test_headers_that_arrive_after_the_redirect_still_go_to_the_right_hop():
    hop = {"url": "http://site.test/", "status": 302, "headers": {}}
    network = events(
        sent(),
        sent(url="http://site.test/next", redirectResponse=hop),
        (
            "responseReceivedExtraInfo",
            {
                "requestId": "1",
                "statusCode": 302,
                "headers": {"Set-Cookie": "first=1", "Location": "http://site.test/next"},
            },
        ),
        (
            "responseReceivedExtraInfo",
            {"requestId": "1", "statusCode": 200, "headers": {"Set-Cookie": "second=1"}},
        ),
        ("responseReceived", {"requestId": "1", "response": {"status": 200, "headers": {}}}),
    )
    record = network.requests["1"]
    assert record.redirects[0]["cookies_set"] == ["first"]
    assert record.redirects[0]["location"] == "http://site.test/next"
    assert record.cookies_set == ["second"]
    assert "location" not in record.response_headers


def test_the_initiator_is_the_innermost_frame_or_the_one_that_scheduled_it():
    frame = {"url": "http://site.test/a.js", "lineNumber": 4}
    direct = {"type": "script", "stack": {"callFrames": [frame]}}
    parser = {"type": "parser", "url": "http://site.test/", "lineNumber": 9}
    scheduled = {
        "type": "script",
        "stack": {
            "callFrames": [],
            "parent": {"callFrames": [{"url": "http://site.test/b.js", "lineNumber": 0}]},
        },
    }
    network = events(
        sent("1", initiator={"type": "other"}),
        sent("2", "http://site.test/x", "Fetch", initiator=direct),
        sent("3", "http://site.test/y", "Fetch", initiator=scheduled),
        sent("4", "http://site.test/z", "Script", initiator=parser),
    )
    assert [network.requests[identity].initiator for identity in "1234"] == [
        {"type": "other", "url": "", "line": None},
        {"type": "script", "url": "http://site.test/a.js", "line": 5},
        {"type": "script", "url": "http://site.test/b.js", "line": 1},
        {"type": "parser", "url": "http://site.test/", "line": 10},
    ]


def test_a_real_visit_names_the_script_behind_each_request(lab_capture):
    origin = lab_capture["origin"]
    assert record_for(lab_capture, "/collectors/passive.js")["initiator"] == {
        "type": "parser",
        "url": f"{origin}/",
        "line": 2,
    }
    # lab/passive.js line 6: setTimeout(() => fetch('/api', ...))
    assert record_for(lab_capture, "/api")["initiator"] == {
        "type": "script",
        "url": f"{origin}/collectors/passive.js",
        "line": 6,
    }


def test_duration_and_timings_come_from_the_browsers_own_clock():
    timing = {
        "requestTime": 100.0,
        "sendStart": 1.0,
        "sendEnd": 1.5,
        "receiveHeadersStart": 21.5,
        "receiveHeadersEnd": 22.0,
    }
    network = events(
        sent(timestamp=100.0, wallTime=1798275480.901),
        (
            "responseReceived",
            {"requestId": "1", "response": {"status": 200, "protocol": "h2", "timing": timing}},
        ),
        ("loadingFinished", {"requestId": "1", "timestamp": 100.25, "encodedDataLength": 673}),
        sent("2", "http://site.test/never", "Fetch", timestamp=101.0, wallTime=1798275481.0),
    )
    done, pending = network.requests["1"], network.requests["2"]
    assert done.started_at == "2026-12-26T08:58:00.901Z"
    assert (done.duration_ms, done.transferred_bytes, done.protocol) == (250.0, 673, "h2")
    assert done.timings == {"send": 0.5, "wait": 20.0, "receive": 228.0}
    assert (pending.duration_ms, pending.transferred_bytes, pending.timings) == (None, None, {})


def test_a_real_visit_writes_a_complete_har(lab_capture):
    from datetime import datetime

    script = record_for(lab_capture, "/collectors/passive.js")
    assert script["duration_ms"] >= 0 and script["transferred_bytes"] > 380
    assert script["protocol"] == "http/1.0" and script["status_text"] == "OK"
    log = json.loads((lab_capture["capture"] / "har.json").read_text())["log"]
    assert log["version"] == "1.2" and log["creator"]["name"] == "peach"
    assert len(log["entries"]) == len(lab_capture["records"])
    for entry in log["entries"]:
        assert set(entry) >= {"startedDateTime", "time", "request", "response", "cache", "timings"}
        datetime.fromisoformat(entry["startedDateTime"])
        assert set(entry["request"]) >= {
            "method", "url", "httpVersion", "cookies", "headers", "queryString", "headersSize",
            "bodySize",
        }
        assert set(entry["response"]) >= {
            "status", "statusText", "httpVersion", "cookies", "headers", "content", "redirectURL",
            "headersSize", "bodySize",
        }
        assert set(entry["timings"]) == {"send", "wait", "receive"}
        assert all({"name", "value"} == set(item) for item in entry["request"]["headers"])
    timed = next(e for e in log["entries"] if e["request"]["url"].endswith("/beacon?purpose=timed"))
    assert timed["request"]["queryString"] == [{"name": "purpose", "value": "timed"}]
    # The page never reads this response, so the browser never reports it finished.
    assert timed["time"] == -1
    loaded = next(e for e in log["entries"] if e["request"]["url"].endswith("/passive.js"))
    assert loaded["time"] == script["duration_ms"] >= 0
    assert all(loaded["timings"][part] >= 0 for part in ("send", "wait", "receive"))
    assert loaded["response"]["_transferSize"] == script["transferred_bytes"]
    posted = next(e for e in log["entries"] if e["request"]["method"] == "POST")
    assert posted["request"]["postData"]["text"] == "loopback"
    assert posted["request"]["cookies"] == [{"name": "lab_local", "value": "[not stored]"}]


def test_a_capture_says_which_browser_made_it_and_when(lab_capture):
    import re
    from datetime import datetime

    import peach

    manifest = json.loads((lab_capture["capture"] / "manifest.json").read_text())
    engine = json.loads((lab_capture["capture"] / "engine.json").read_text())
    assert re.search(r"Chrome/\d+\.", engine["browser_version"])
    assert engine["user_agent"].startswith("Mozilla/5.0")
    assert engine["v8_version"] and engine["protocol_version"]
    assert manifest["engine"]["browser_version"] == engine["browser_version"]
    assert manifest["peach_version"] == peach.__version__
    started = datetime.fromisoformat(manifest["started_at"])
    finished = datetime.fromisoformat(manifest["finished_at"])
    # The lab visit dwells for one second.
    assert 1 <= (finished - started).total_seconds() < 60
    first = min(item["started_at"] for item in lab_capture["records"])
    assert started <= datetime.fromisoformat(first) <= finished


def test_the_document_is_kept_as_the_server_sent_it(lab_capture):
    document = next(item for item in lab_capture["records"] if item["resource_type"] == "Document")
    served = (lab_capture["capture"] / document["body"]["path"]).read_bytes()
    assert served == (Path(__file__).parents[1] / "lab/index.html").read_bytes()
    # page.html is the DOM afterwards, which the browser has rewritten.
    assert (lab_capture["capture"] / "page.html").read_bytes() != served


def test_real_script_fingerprint_and_behavior(lab_capture):
    from peach.analysis import analyze

    report = analyze(lab_capture["capture"])
    script = record_for(lab_capture, "/collectors/passive.js")
    (observed,) = [row for row in report["scripts"] if row["url"] == script["url"]]
    assert observed["sha256"] == script["body"]["sha256"]
    assert observed["initiated_requests"] == 1
    assert "outbound-api" in observed["indicators"]
    assert observed["classification"] == "review"
    assert record_for(lab_capture, "/")["main_document"]
    assert not script["main_document"]
