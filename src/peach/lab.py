from __future__ import annotations

import json
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

FIXTURE_DIR = Path(__file__).resolve().parents[2] / "tests/fixtures/lab_inband_tamper"
FIXTURE_ROUTES = {
    "/lab/lab-fixture-inband-hooks.html": (
        "lab-fixture-inband-hooks.html",
        "text/html; charset=utf-8",
    ),
    "/lab/collector-clean.html": ("collector-clean.html", "text/html; charset=utf-8"),
    "/lab/collector-inband-hooked.html": (
        "collector-inband-hooked.html",
        "text/html; charset=utf-8",
    ),
    "/lab/inband-aspect-hook.js": ("inband-aspect-hook.js", "application/javascript"),
    "/lab/lab-sensor.js": ("lab-sensor.js", "application/javascript"),
}


class LabServer(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def __init__(self, address, handler):
        super().__init__(address, handler)
        self.beacons = []
        self.beacon_lock = threading.Lock()

    def record_beacon(self, path: str, body: bytes) -> None:
        try:
            payload = json.loads(body.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            payload = None
        with self.beacon_lock:
            if len(self.beacons) >= 100:
                del self.beacons[0]
            self.beacons.append(
                {
                    "path": path,
                    "bytes": len(body),
                    "payload": payload,
                    "body_sha256": __import__("hashlib").sha256(body).hexdigest(),
                }
            )

    def beacon_snapshot(self):
        with self.beacon_lock:
            return list(self.beacons)


class Handler(BaseHTTPRequestHandler):
    server_version = "PeachLoopback/1"

    def do_GET(self):
        prefix = self.path.split("?", 1)[0]
        status = {"/forbidden": 403, "/limited": 429, "/challenge": 403}.get(prefix)
        if self.path.startswith("/redirect"):
            self.send_response(302)
            origin = self.headers.get("Host", "localhost")
            self.send_header("Location", f"http://{origin}/")
            self.end_headers()
            return
        if status:
            content = "Explicit measured access denial. No retry or CAPTCHA automation."
            self.send_response(status)
            self.send_header("Content-Type", "text/plain")
            self.send_header("Content-Length", str(len(content)))
            self.end_headers()
            self.wfile.write(content.encode())
            return
        if prefix in FIXTURE_ROUTES:
            filename, content_type = FIXTURE_ROUTES[prefix]
            body = (FIXTURE_DIR / filename).read_bytes()
        elif prefix == "/lab/framed.html":
            # A frame from another host name: localhost, when the page is on 127.0.0.1.
            port = self.server.server_address[1]
            body = (
                "<!doctype html><title>Framed</title>"
                f'<iframe src="http://localhost:{port}/"></iframe>'
            ).encode()
            content_type = "text/html; charset=utf-8"
        elif prefix == "/robots.txt":
            body = b"User-agent: *\nDisallow: /private\n"
            content_type = "text/plain"
        elif prefix in {"/beacon", "/api"}:
            body = b'{"loopback": true}'
            content_type = "application/json"
        elif prefix in {"/collectors/passive.js", "/passive.js"}:
            body = (Path(__file__).parents[2] / "lab/passive.js").read_bytes()
            content_type = "application/javascript"
        else:
            body = (Path(__file__).parents[2] / "lab/index.html").read_bytes()
            content_type = "text/html; charset=utf-8"
        if prefix in FIXTURE_ROUTES:
            content_type = FIXTURE_ROUTES[prefix][1]
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        length = self.headers.get("Content-Length", 0)
        body = b""
        if isinstance(length, int) or length.isdigit():
            body = self.rfile.read(min(int(length), 65536))
        if self.path.split("?", 1)[0] == "/lab/beacon":
            self.server.record_beacon(self.path, body)
        self.do_GET()

    def log_message(self, *args):
        pass


def serve(host="127.0.0.1", port=0):
    server = LabServer((host, port), Handler)
    return server
