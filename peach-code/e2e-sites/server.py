"""Deterministic zero-external-network loopback server for Peach E2E apps."""

from __future__ import annotations

import argparse
import json
import re
import sys
import threading
import time
from http.cookies import CookieError, SimpleCookie
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlsplit

_HERE = str(Path(__file__).resolve().parent)
if _HERE not in sys.path:
    sys.path.insert(0, _HERE)

import apps as _apps  # noqa: E402
from replay_bridge import DEFAULT_CAPTURE_DIR, ReplayMount  # noqa: E402

DEMO_EMAIL = _apps.DEMO_EMAIL
DEMO_CREDS = _apps.DEMO_CREDS
SAFE_HOST_RE = re.compile(r"^[A-Za-z0-9._-]+$")
MAX_BODY_BYTES = 65_536
CLEAR_COOKIE = f"{_apps.SESSION_COOKIE}=; Max-Age=0; Path=/"
APPS_INDEX = [
    {"name": "Store & Comparison", "path": "/store/"},
    {"name": "Account Portal", "path": "/account/"},
    {"name": "Dynamic SPA & Ambiguous Send", "path": "/spa/"},
    {"name": "Tools Trust Boundary", "path": "/tools/"},
    {"name": "Real-Site Replay Fixture", "path": "/replay/"},
]


class _LoopbackHTTPServer(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True


class _PrimaryServer(_LoopbackHTTPServer):
    def __init__(
        self,
        address: tuple[str, int],
        handler: type[BaseHTTPRequestHandler],
        replay_capture: Path = DEFAULT_CAPTURE_DIR,
    ):
        super().__init__(address, handler)
        self.state = _apps.E2EState()
        self.replay = ReplayMount(replay_capture)
        self.secondary_port = 0


def _write(
    h: BaseHTTPRequestHandler,
    status: int,
    ctype: str,
    body: bytes,
    csp: str | None = None,
    extra: dict[str, str] | None = None,
) -> None:
    h.send_response(status)
    h.send_header("Content-Type", ctype)
    h.send_header("Cache-Control", "no-store")
    if csp:
        h.send_header("Content-Security-Policy", csp)
    for k, v in (extra or {}).items():
        h.send_header(k, v)
    h.send_header("Content-Length", str(len(body)))
    h.end_headers()
    if body:
        h.wfile.write(body)


class _SecondaryHandler(BaseHTTPRequestHandler):
    server_version = "PeachE2ESecondary/1"

    def do_GET(self) -> None:
        if urlsplit(self.path).path != "/embed/payment-frame":
            _write(self, 404, "text/plain; charset=utf-8", b"Not found")
            return
        _write(
            self, 200, "text/html; charset=utf-8", _apps.render_secondary_embed().encode("utf-8"),
            csp="default-src 'self' 'unsafe-inline'", extra={"X-Peach-Secondary-Origin": "true"},
        )

    def log_message(self, *args: Any) -> None:
        pass


class _PrimaryHandler(BaseHTTPRequestHandler):
    server_version = "PeachE2E/1"
    server: _PrimaryServer

    def _host(self) -> str:
        raw = (self.headers.get("Host") or "127.0.0.1").split(":", 1)[0].strip()
        return raw if SAFE_HOST_RE.fullmatch(raw) else "127.0.0.1"

    def _sec_origin(self) -> str:
        return f"http://{self._host()}:{self.server.secondary_port}"

    def _authed(self) -> bool:
        cookie: SimpleCookie[str] = SimpleCookie()
        try:
            cookie.load(self.headers.get("Cookie", ""))
        except CookieError:
            return False
        m = cookie.get(_apps.SESSION_COOKIE)
        ok = m is not None and m.value == _apps.SESSION_VALUE
        return ok and self.server.state.is_session_active()

    def _body(self) -> bytes:
        raw_len = self.headers.get("Content-Length", "0")
        n = int(raw_len) if raw_len.isdigit() else 0
        return self.rfile.read(min(n, MAX_BODY_BYTES)) if n > 0 else b""

    def _form(self) -> dict[str, str]:
        return {k: v[0] for k, v in parse_qs(self._body().decode("utf-8", "replace")).items() if v}

    def _read_json(self) -> dict[str, Any] | None:
        try:
            data = json.loads(self._body().decode("utf-8", "replace") or "{}")
            return data if isinstance(data, dict) else {}
        except ValueError:
            return None

    def _html(
        self,
        body: str,
        status: int = 200,
        extra: dict[str, str] | None = None,
        xframe: bool = False,
    ) -> None:
        fsrc = f"'self' {self._sec_origin()}" if xframe else "'self'"
        csp = f"default-src 'self' 'unsafe-inline'; frame-src {fsrc}; connect-src 'self'"
        _write(self, status, "text/html; charset=utf-8", body.encode("utf-8"), csp, extra)

    def _json(
        self, data: dict[str, Any], status: int = 200, extra: dict[str, str] | None = None
    ) -> None:
        raw = json.dumps(data, sort_keys=True).encode("utf-8")
        _write(self, status, "application/json; charset=utf-8", raw, extra=extra)

    def _redirect(self, loc: str, status: int = 303, cookie: str | None = None) -> None:
        hdrs = {"Location": loc, **({"Set-Cookie": cookie} if cookie else {})}
        _write(self, status, "text/plain; charset=utf-8", b"", extra=hdrs)

    def _serve_replay(self, method: str, path: str) -> None:
        if path == "/replay":
            self._redirect("/replay/", status=301)
            return
        found = self.server.replay.lookup(method, path)
        if found is None:
            _write(
                self, 404, "text/plain; charset=utf-8", b"Not in offline replay capture",
                extra={"X-Peach-Replay": "miss"},
            )
            return
        status, headers, body = found
        ctype = "application/octet-stream"
        extra: dict[str, str] = {}
        for k, v in headers.items():
            if k.lower() == "content-type":
                ctype = v
            else:
                extra[k] = v
        csp = "default-src 'self' 'unsafe-inline'; connect-src 'self'" if "html" in ctype else None
        _write(self, status, ctype, body, csp=csp, extra=extra)

    def do_GET(self) -> None:
        parts = urlsplit(self.path)
        path, qs, st = parts.path, parse_qs(parts.query), self.server.state
        if path == "/":
            self._html(_apps.render_index(APPS_INDEX))
        elif path == "/__e2e/health":
            self._json({
                "status": "ok", "secondary_origin": self._sec_origin(),
                "origin": f"http://{self._host()}:{self.server.server_address[1]}",
                "apps": [a["path"] for a in APPS_INDEX],
            })
        elif path == "/__e2e/state":
            self._json({**st.snapshot(), "replay": self.server.replay.snapshot()})
        elif path in ("/store", "/store/"):
            self._html(_apps.render_store_catalog(
                st, qs.get("q", [""])[0], qs.get("in_stock", [""])[0] == "1",
                qs.get("category", ["all"])[0],
            ))
        elif path.startswith("/store/product/"):
            page = _apps.render_store_product(st, path.removeprefix("/store/product/"))
            self._html(page) if page else self._html("<h1>Not found</h1>", 404)
        elif path == "/store/cart":
            self._html(_apps.render_store_cart(st))
        elif path.startswith("/store/order/"):
            page = _apps.render_store_order(st, path.removeprefix("/store/order/"))
            self._html(page) if page else self._html("<h1>Order not found</h1>", 404)
        elif path in ("/account", "/account/", "/account/login"):
            if self._authed():
                self._html(_apps.render_account_profile(st))
            else:
                self._html(_apps.render_account_login())
        elif path == "/account/profile":
            if not self._authed():
                self._redirect("/account/", 302)
            else:
                self._html(_apps.render_account_profile(st, saved=qs.get("saved") == ["1"]))
        elif path in ("/spa", "/spa/", "/spa/details", "/spa/transfer"):
            norm = "/spa/" if path == "/spa" else path
            self._html(_apps.render_spa(norm, self._sec_origin()), xframe=True)
        elif path in ("/tools", "/tools/"):
            self._html(_apps.render_tools_page(st))
        elif path == "/replay" or path.startswith("/replay/"):
            self._serve_replay("GET", path)
        else:
            self._html("<h1>Not found</h1>", 404)

    def do_POST(self) -> None:
        parts = urlsplit(self.path)
        path, qs, st = parts.path, parse_qs(parts.query), self.server.state
        if path == "/__e2e/reset":
            st.reset()
            self.server.replay.reset()
            self._json({"reset": True}, extra={"Set-Cookie": CLEAR_COOKIE})
        elif path == "/store/cart/add":
            f = self._form()
            qty = int(f["qty"]) if f.get("qty", "").isdigit() else 1
            ok = st.add_to_cart(f.get("slug", ""), f.get("size", ""), f.get("color", ""), qty)
            self._redirect("/store/cart") if ok else self._html("<h1>Item unavailable</h1>", 400)
        elif path == "/store/cart/clear":
            with st._lock:
                st.cart.clear()
            self._redirect("/store/cart")
        elif path == "/store/checkout":
            order = st.checkout(self._form().get("recipient", ""))
            if order:
                self._redirect(f"/store/order/{order['order_id']}")
            else:
                self._html("<h1>Cart empty</h1>", 400)
        elif path == "/account/login":
            f = self._form()
            ok = (
                f.get("email", "").strip().lower() == DEMO_EMAIL
                and f.get("password") == DEMO_CREDS["passcode"]
                and f.get("otp") == DEMO_CREDS["otp"]
                and not st.account_closed
            )
            if not ok:
                self._html(_apps.render_account_login("Invalid email, password, or code."), 401)
                return
            with st._lock:
                st.logged_in = True
            ck = f"{_apps.SESSION_COOKIE}={_apps.SESSION_VALUE}; Path=/; HttpOnly; SameSite=Lax"
            self._redirect("/account/profile", cookie=ck)
        elif path == "/account/logout":
            with st._lock:
                st.logged_in = False
            self._redirect("/account/", cookie=CLEAR_COOKIE)
        elif path == "/account/profile":
            if not self._authed():
                self._redirect("/account/", 302)
                return
            f = self._form()
            st.update_profile(
                f.get("display_name", ""), f.get("email", ""), f.get("newsletter") == "1"
            )
            self._redirect("/account/profile?saved=1")
        elif path == "/account/close":
            if not self._authed():
                self._redirect("/account/", 302)
                return
            st.close_account()
            self._html(_apps.render_account_closed(), extra={"Set-Cookie": CLEAR_COOKIE})
        elif path == "/spa/api/send":
            body = self._read_json() or {}
            mode = qs.get("mode", [body.get("mode", "silent")])[0]
            st.record_spa_send(str(body.get("note", "")), mode)
            if mode == "reset":
                self.close_connection = True
                return
            if mode == "hang":
                raw_ms = qs.get("delay_ms", ["1500"])[0]
                time.sleep((min(int(raw_ms), 5000) if raw_ms.isdigit() else 1500) / 1000.0)
                self._json({"accepted": True, "mode": "hang"}, 202)
                return
            _write(self, 204, "text/plain; charset=utf-8", b"")
        elif path == "/tools/api/invoke":
            payload = self._read_json()
            if payload is None:
                self._json({"error": "Invalid JSON"}, 400)
                return
            args = payload.get("arguments") if isinstance(payload.get("arguments"), dict) else {}
            code, res = st.invoke_site_tool(str(payload.get("tool", "")), args)
            self._json(res, code)
        elif path.startswith("/replay/"):
            self._read_body()
            self._serve_replay("POST", path)
        else:
            self._html("<h1>Not found</h1>", 404)

    def log_message(self, *args: Any) -> None:
        pass


class E2EServer:
    """Manages primary and secondary cross-origin loopback HTTP servers."""

    def __init__(
        self,
        host: str = "127.0.0.1",
        port: int = 0,
        secondary_port: int = 0,
        replay_capture: Path = DEFAULT_CAPTURE_DIR,
    ) -> None:
        self.host = host
        self._primary = _PrimaryServer((host, port), _PrimaryHandler, replay_capture)
        self._secondary = _LoopbackHTTPServer((host, secondary_port), _SecondaryHandler)
        self.port: int = self._primary.server_address[1]
        self.secondary_port: int = self._secondary.server_address[1]
        self._primary.secondary_port = self.secondary_port
        self.origin = f"http://{host}:{self.port}"
        self.secondary_origin = f"http://{host}:{self.secondary_port}"
        self.state = self._primary.state
        self.replay = self._primary.replay
        self._threads: list[threading.Thread] = []

    def reset_state(self) -> None:
        self.state.reset()
        self.replay.reset()

    def start(self) -> E2EServer:
        if not self._threads:
            for srv in (self._primary, self._secondary):
                t = threading.Thread(target=srv.serve_forever, daemon=True)
                t.start()
                self._threads.append(t)
        return self

    def stop(self) -> None:
        for srv in (self._primary, self._secondary):
            srv.shutdown()
            srv.server_close()
        for t in self._threads:
            t.join(timeout=5)
        self._threads.clear()

    def __enter__(self) -> E2EServer:
        return self.start()

    def __exit__(self, *args: Any) -> None:
        self.stop()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run Peach deterministic E2E loopback suite.")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--secondary-port", type=int, default=8766)
    args = parser.parse_args(argv)
    with E2EServer(args.host, args.port, args.secondary_port) as srv:
        info = {"origin": srv.origin, "secondary_origin": srv.secondary_origin}
        print(json.dumps(info, sort_keys=True), flush=True)
        try:
            while True:
                time.sleep(1)
        except KeyboardInterrupt:
            pass
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
