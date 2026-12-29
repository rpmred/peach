"""A real Firefox, driven over WebDriver BiDi. Runs wherever Firefox is installed."""

import json
import os
import shutil
import threading
from pathlib import Path

import pytest

from peach.analysis import analyze, compare
from peach.cli import main
from peach.lab import serve


def firefox():
    choices = [
        os.environ.get("PEACH_FIREFOX"),
        shutil.which("firefox"),
        "/Applications/Firefox.app/Contents/MacOS/firefox",
    ]
    found = next((item for item in choices if item and Path(item).is_file()), None)
    if found is None and os.environ.get("PEACH_REQUIRE_FIREFOX"):
        pytest.fail("PEACH_REQUIRE_FIREFOX is set and no Firefox was found")
    if found is None:
        pytest.skip("Firefox is not installed")
    return found


def test_a_real_firefox_visits_the_lab(tmp_path, capsys):
    binary = firefox()
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    recipe = tmp_path / "recipe.json"
    recipe.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": f"http://127.0.0.1:{server.server_address[1]}/",
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
                "engine_family": "firefox",
                "browser_executable": binary,
                "screenshot": True,
                "output": str(tmp_path / "captures"),
                "budget": {"dwell_seconds": 3},
            }
        )
    )
    try:
        status = main(["client", str(recipe)])
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    output = capsys.readouterr()
    assert status == 0, output.out + output.err
    result = json.loads(output.out)
    assert (result["count"], result["failed"]) == (1, 0)
    capture = Path(result["captures"][0]["capture"])

    page = json.loads((capture / "page.json").read_text())
    assert page["title"] == "Authorized measurement lab"
    assert "Firefox/" in page["userAgent"]
    # Firefox says so itself when it is driven this way; peach records it, never hides it.
    assert page["webdriver"] is True
    assert "Peach detector laboratory" in (capture / "page.html").read_text()
    assert (capture / "page.png").read_bytes().startswith(b"\x89PNG")
    methods = [item["method"] for item in json.loads((capture / "bidi-commands.json").read_text())]
    assert methods[0] == "session.new" and "browsingContext.navigate" in methods
    manifest = json.loads((capture / "manifest.json").read_text())
    assert manifest["engine"] == {"family": "firefox", "transport": "webdriver-bidi"}
    assert analyze(capture)["native_trace_coverage"] is False
    assert compare(capture, capture)["left_engine"] == "firefox"
