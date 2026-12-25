from __future__ import annotations

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path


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
        if prefix in {"/beacon", "/api"}:
            body = b'{"loopback": true}'
            content_type = "application/json"
        elif prefix in {"/collectors/passive.js", "/passive.js"}:
            body = (Path(__file__).parents[2] / "lab/passive.js").read_bytes()
            content_type = "application/javascript"
        else:
            body = (Path(__file__).parents[2] / "lab/index.html").read_bytes()
            content_type = "text/html; charset=utf-8"
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        length = self.headers.get("Content-Length", 0)
        if isinstance(length, int) or length.isdigit():
            self.rfile.read(min(int(length), 65536))
        self.do_GET()

    def log_message(self, *args):
        pass


def serve(host="127.0.0.1", port=0):
    return ThreadingHTTPServer((host, port), Handler)
