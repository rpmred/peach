"""What a commercial page does that the lab's own pages do not: frames from other hosts,
more requests than the budget, a robots.txt that is large or never answered."""

import json
import socket
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

import pytest

from peach import scanner
from peach.cli import build_parser, main, scan_options
from peach.client import chromium_executable
from peach.errors import CDPError, ConfigurationError
from peach.lab import serve
from peach.models import Budget
from peach.network import Network

IMAGE = "visiblev8/vv8-base@sha256:" + "a" * 64


def sent(identity, url, kind, frame):
    request = {"url": url, "method": "GET", "headers": {}}
    params = {"requestId": identity, "type": kind, "request": request, "frameId": frame}
    return {"method": "Network.requestWillBeSent", "params": params}


def test_a_frame_from_another_host_is_a_resource_but_leaving_the_site_is_refused():
    network = Network(Budget(), ["site.test"], False)
    network.main_frame = "main"
    network.event(sent("1", "https://site.test/", "Document", "main"))
    network.event(sent("2", "https://ads.example/frame.html", "Document", "child"))
    assert network.requests["2"].url == "https://ads.example/frame.html"
    with pytest.raises(CDPError, match="outside authorized target hosts: elsewhere.example"):
        network.event(sent("3", "https://elsewhere.example/", "Document", "main"))


def test_before_the_pages_frame_is_known_every_document_is_checked():
    network = Network(Budget(), ["site.test"], False)
    with pytest.raises(CDPError, match="outside authorized target hosts"):
        network.event(sent("1", "https://elsewhere.example/", "Document", "any"))


def test_requests_past_the_budget_are_counted_and_the_capture_goes_on():
    network = Network(Budget(max_requests=2), ["site.test"], False)
    for number in range(5):
        network.event(sent(str(number), f"https://site.test/{number}", "Fetch", "main"))
    finished = {"requestId": "4", "timestamp": 1.0, "encodedDataLength": 10}
    network.event({"method": "Network.loadingFinished", "params": finished})
    assert sorted(network.requests) == ["0", "1"]
    assert network.dropped == 3


@pytest.fixture
def visit(tmp_path):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()

    def run(path, capsys, **budget):
        recipe = tmp_path / "recipe.json"
        recipe.write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": True,
                    "target": f"http://127.0.0.1:{server.server_address[1]}{path}",
                    "allow_hosts": ["127.0.0.1"],
                    "allow_local": True,
                    "screenshot": False,
                    "output": str(tmp_path / "captures"),
                    "budget": {"dwell_seconds": 1.5, **budget},
                }
            )
        )
        status = main(["client", str(recipe)])
        output = capsys.readouterr()
        assert status == 0, output.out + output.err
        result = json.loads(output.out)["captures"][0]
        return result, Path(result["capture"])

    yield run
    server.shutdown()
    server.server_close()
    thread.join()


def test_a_real_page_with_a_frame_from_another_host_is_captured(visit, capsys):
    result, capture = visit("/lab/framed.html", capsys)
    network = json.loads((capture / "network.json").read_text())
    documents = [item for item in network if item["resource_type"] == "Document"]
    framed = [item for item in documents if urlsplit(item["url"]).hostname == "localhost"]
    assert framed and not any(item["main_document"] for item in framed)
    page = next(item for item in documents if item["main_document"])
    assert page["status"] == 200 and urlsplit(page["url"]).hostname == "127.0.0.1"
    assert json.loads((capture / "page.json").read_text())["title"] == "Framed"


def test_a_real_page_with_more_requests_than_the_budget_is_still_captured(visit, capsys):
    result, capture = visit("/", capsys, max_requests=2)
    assert result["result"]["network_requests"] == 2
    dropped = result["result"]["requests_not_recorded"]
    assert dropped >= 1
    warnings = json.loads((capture / "capture-warnings.json").read_text())
    assert {"requests_not_recorded": dropped, "limit": 2} in warnings
    assert json.loads((capture / "manifest.json").read_text())["status"] == "captured"


def test_scan_takes_its_budget_from_the_command_line():
    arguments = ["scan", "https://shop.example/", "--engine-image", IMAGE, "--authorized"]
    assert scan_options(build_parser().parse_args(arguments)).budget.max_requests == 150
    arguments += ["--max-requests", "500", "--max-trace-bytes", "268435456"]
    budget = scan_options(build_parser().parse_args(arguments)).budget
    assert (budget.max_requests, budget.max_trace_bytes) == (500, 268_435_456)
    assert budget.max_body_bytes == Budget().max_body_bytes


class Policy(BaseHTTPRequestHandler):
    def do_GET(self):
        body = self.server.body
        self.send_response(200)
        self.send_header("Content-Type", "text/plain")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


@pytest.fixture
def policy_server():
    server = ThreadingHTTPServer(("127.0.0.1", 0), Policy)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    yield server, f"http://127.0.0.1:{server.server_address[1]}"
    server.shutdown()
    server.server_close()
    thread.join()


def test_a_robots_file_as_large_as_a_big_sites_is_read(policy_server):
    server, origin = policy_server
    rules = "".join(f"Disallow: /account/{number}\n" for number in range(6000))
    server.body = f"User-agent: *\n{rules}Disallow: /private\n".encode()
    assert 65_536 < len(server.body) < scanner.ROBOTS_LIMIT
    assert scanner.check_robots(f"{origin}/private/x")["allowed"] is False
    assert scanner.check_robots(f"{origin}/")["allowed"] is True


def test_a_robots_file_past_the_limit_is_refused(policy_server):
    server, origin = policy_server
    server.body = b"User-agent: *\n" + b"Disallow: /x\n" * 45_000
    with pytest.raises(ConfigurationError, match="exceeds the authorization check limit"):
        scanner.check_robots(f"{origin}/")


def test_a_site_that_never_answers_is_reported_as_unreachable():
    with socket.socket() as silent:
        silent.bind(("127.0.0.1", 0))
        silent.listen(1)
        url = f"http://127.0.0.1:{silent.getsockname()[1]}/"
        with pytest.raises(scanner.RobotsUnreachable):
            scanner.check_robots(url, timeout=0.5)


def test_a_site_that_does_not_answer_is_asked_through_the_engine(monkeypatch, tmp_path, capsys):
    asked = []
    monkeypatch.setattr(scanner.NativeDocker, "preflight", lambda self: {"family": "chromium"})

    def silent(url):
        raise scanner.RobotsUnreachable("no answer")

    def through_engine(engine, url, hosts, lab=False):
        asked.append((url, hosts))
        return {"allowed": False, "status": 200, "url": "https://shop.example/robots.txt"}

    monkeypatch.setattr(scanner, "check_robots", silent)
    monkeypatch.setattr(scanner, "engine_robots", through_engine)
    arguments = ["scan", "https://shop.example/", "--engine-image", IMAGE, "--authorized"]
    assert main([*arguments, "--output", str(tmp_path)]) == 2
    failure = json.loads(capsys.readouterr().err)
    assert failure["message"] == (
        "Robots policy disallows this target: https://shop.example/robots.txt"
    )
    assert asked == [("https://shop.example/", ["shop.example"])]
