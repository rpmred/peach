import json
import os
import shutil
import signal
import subprocess
import sys
import tempfile
import threading
import time
from pathlib import Path

import pytest

from peach.client import chromium_executable
from peach.lab import serve

SOURCE = str(Path(__file__).parents[1] / "src")


def processes_using(path):
    found = subprocess.run(["pgrep", "-f", str(path)], capture_output=True, text=True)
    return found.stdout.split()


@pytest.mark.parametrize("number", [signal.SIGTERM, signal.SIGHUP, signal.SIGINT])
def test_stopping_peach_stops_its_browser_and_removes_the_profile(tmp_path, number):
    if chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")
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
                "screenshot": False,
                "output": str(tmp_path / "captures"),
                "budget": {"dwell_seconds": 30},
            }
        )
    )
    # Not under tmp_path: Chrome on Linux does not start when TMPDIR is that long a path.
    scratch = Path(tempfile.mkdtemp(prefix="peach-"))
    peach = subprocess.Popen(
        [sys.executable, "-m", "peach.cli", "client", str(recipe)],
        env={**os.environ, "PYTHONPATH": SOURCE, "TMPDIR": str(scratch)},
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )
    try:
        deadline = time.monotonic() + 60
        while not list(scratch.glob("peach-profile-*/DevToolsActivePort")):
            assert peach.poll() is None, f"peach exited: {peach.stderr.read()[-600:]}"
            assert time.monotonic() < deadline, "browser did not start"
            time.sleep(0.05)
        time.sleep(1)  # Into the dwell.
        assert processes_using(scratch)
        peach.send_signal(number)
        _, errors = peach.communicate(timeout=30)
        assert peach.returncode == 128 + number
        assert json.loads(errors.strip().splitlines()[-1])["failure"] == "Interrupted"
        assert "Traceback" not in errors
        deadline = time.monotonic() + 10
        while processes_using(scratch) and time.monotonic() < deadline:
            time.sleep(0.1)
        assert processes_using(scratch) == []
        assert list(scratch.glob("peach-profile-*")) == []
    finally:
        if peach.poll() is None:
            peach.kill()
        subprocess.run(["pkill", "-9", "-f", str(scratch)], check=False)
        shutil.rmtree(scratch, ignore_errors=True)
        server.shutdown()
        server.server_close()
        thread.join()
