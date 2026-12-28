"""One engine of the desktop test bed: WebKit on Linux, through GTK. See ../README.md.

The page reader runs in a script world of its own, from inside the program. The press is
made by the display server (xdotool), as a person's mouse would be: this engine's toolkit
has no call of its own for it that we have tried.
"""

import faulthandler
import http.server
import json
import pathlib
import subprocess
import sys
import threading
import time

import gi

gi.require_version("Gtk", "3.0")
gi.require_version("WebKit2", "4.1")
from gi.repository import GLib, Gtk, WebKit2  # noqa: E402

# What a page can tell: whether a click was real, and its own height at load and at each change.
REPORT = """<script>addEventListener('click', e => navigator.sendBeacon('/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);
navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);
addEventListener('resize', () => navigator.sendBeacon('/height?at=resize&is=' + innerHeight + '&on=' + location.pathname));
window.found = typeof collect + ' ' + typeof peachPage;</script>"""
PAGES = {
    "/": "<!doctype html><meta charset=utf-8><title>Parcel office</title><h1>Parcel office</h1>"
    "<p>We keep your parcels safe.</p><a href='/hours'>Opening hours</a>" + REPORT,
    "/hours": "<!doctype html><meta charset=utf-8><title>Opening hours</title><h1>Opening hours</h1>"
    "<p>Weekdays 9 to 5.</p>" + REPORT,
}
seen = []


class Site(http.server.BaseHTTPRequestHandler):
    def answer(self):
        seen.append(f"{self.command} {self.path}")
        self.rfile.read(int(self.headers.get("Content-Length") or 0))
        body = PAGES.get(self.path)
        if body is None:
            self.send_response(204)
            self.send_header("Content-Length", "0")
            self.end_headers()
            return
        data = body.encode()
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    do_GET = do_POST = answer

    def log_message(self, *args):
        pass


class WebKitGtkPage:
    """One page, with the same few methods that chrome.js gives the host."""

    def __init__(self, reader):
        self.reader = reader.replace("export function", "function")
        self.window = Gtk.Window(title="Peach")
        self.window.set_default_size(1280, 800)
        self.view = WebKit2.WebView()
        # WebKit forgets a named world as soon as nothing holds it, and evaluating in one lets go
        # after every call. Naming the world in a user script holds it for as long as the program
        # runs (WebKitUserContent.cpp, webkitContentWorld). This one is empty and never added.
        self.holds_world = WebKit2.UserScript.new_for_world(
            "", WebKit2.UserContentInjectedFrames.TOP_FRAME, WebKit2.UserScriptInjectionTime.START,
            "reader", None, None,
        )
        self.window.add(self.view)
        self.window.show_all()
        self.window.present()
        self.wait(1.0)

    def wait(self, seconds):
        """Let the window and the page work for a while."""
        loop = GLib.MainLoop()
        GLib.timeout_add(int(seconds * 1000), loop.quit)
        loop.run()

    def until(self, done, seconds=30):
        end = time.monotonic() + seconds
        while not done() and time.monotonic() < end:
            self.wait(0.1)
        return done()

    def open(self, url):
        """Load an address. Returns what went wrong, or None when the page has loaded."""
        state = {}
        finished = self.view.connect(
            "load-changed", lambda view, event: event == WebKit2.LoadEvent.FINISHED and state.setdefault("done", True)
        )
        failed = self.view.connect("load-failed", lambda view, event, uri, error: state.setdefault("error", error.message))
        self.view.load_uri(url)
        self.until(lambda: state, 60)
        self.view.disconnect(finished)
        self.view.disconnect(failed)
        return None if state.get("done") and "error" not in state else state.get("error", "The page did not load in time")

    @property
    def status(self):
        """How the site answered the page that is loaded."""
        return self.view.get_main_resource().get_response().get_status_code()

    def evaluate(self, script, world):
        state = {}

        def finish(view, result):
            try:
                state["value"] = view.evaluate_javascript_finish(result).to_string()
            except GLib.Error as error:
                state["error"] = error.message

        self.view.evaluate_javascript(script, -1, world, None, None, finish)
        self.until(lambda: state)
        if "value" not in state:
            raise RuntimeError(state.get("error", "The script did not answer"))
        return json.loads(state["value"])

    def run(self, call):
        """Run one call of page.js, such as collect("o-1"), in a world the page's scripts cannot reach."""
        return self.evaluate(f"{self.reader}\nJSON.stringify({call})", "reader")

    def as_the_page(self, expression):
        """Evaluate in the page's own world, as the page's scripts would. Only tests need this."""
        return self.evaluate(f"JSON.stringify({expression})", None)

    def press(self, x, y):
        """A real press and release of the mouse at a point in the page."""
        found, left, top = self.view.get_window().get_origin()
        subprocess.run(["xdotool", "mousemove", str(left + round(x)), str(top + round(y)), "click", "1"], check=True)


def check():
    site = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Site)
    threading.Thread(target=site.serve_forever, daemon=True).start()
    address = f"http://127.0.0.1:{site.server_address[1]}"
    reader = (pathlib.Path(__file__).parents[3] / "src/peach/extension/page.js").read_text()

    page = WebKitGtkPage(reader)
    assert page.open(address + "/") is None
    assert page.status == 200, page.status

    # What this engine's world keeps from one call to the next.
    page.evaluate("globalThis.a = 1; window.b = 2; var c = 3; self.d = new Map([[1, document.body]]); '1'", "reader")
    print("WORLD KEEPS", page.evaluate(
        "JSON.stringify([typeof globalThis.a, typeof window.b, typeof c, typeof self.d, globalThis === window])", "reader"))

    # The same page.js that the Chrome host uses reads this page.
    read = page.run('collect("o-1")')
    assert read["title"] == "Parcel office", read
    links = [element for element in read["elements"] if element["name"] == "Opening hours"]
    assert len(links) == 1, read["elements"]
    assert links[0]["role"] == "link" and links[0]["submits"] == "no", links
    assert any(block["text"] == "We keep your parcels safe." for block in read["text"]), read["text"]

    # The page's own scripts cannot see the reader or what it keeps.
    found = page.as_the_page("window.found + ' ' + typeof collect + ' ' + typeof peachPage")
    assert found == "undefined undefined undefined undefined", found

    # A press at the place the reader names is real input to the page, and the link is followed.
    spot = page.run(f'locate("o-1", {json.dumps(links[0]["ref"])})')
    kept = page.run("({id: globalThis.peachPage?.id, refs: [...(globalThis.peachPage?.nodes?.keys() ?? [])]})")
    assert "x" in spot, (spot, links[0], kept)
    page.press(spot["x"], spot["y"])
    page.until(lambda: "GET /hours" in seen, 10)
    page.wait(1.0)
    assert "GET /hours" in seen, (seen, spot)
    assert "POST /clicked?trusted=true&on=/" in seen, seen

    # Rule 11: the page saw no change of its own height while it was read and pressed.
    assert not any("at=resize" in line for line in seen), seen

    # Not pass or fail: what this engine tells a page about itself, for the test bed's record.
    print("ENGINE REPORT " + json.dumps({
        "engine": "webkitgtk",
        "userAgent": page.as_the_page("navigator.userAgent"),
        "webdriver": page.as_the_page("String(navigator.webdriver)"),
        "heights": " ".join(line for line in seen if "/height?" in line),
    }))


if __name__ == "__main__":
    # A hang says where it is, and ends the run.
    faulthandler.dump_traceback_later(180, exit=True)
    try:
        check()
    except BaseException:
        print("FAILED")
        raise
    print("PASSED")
    sys.exit(0)
