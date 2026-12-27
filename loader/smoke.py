"""Run a built peach end to end: loader, second stage, real Chrome, thumbnail window.

Usage: smoke.py LOADER VERSION [--no-overlay]. Starts from an empty cache so the loader
must fetch its second stage. PEACH_URL, when set, points the loader at unreleased assets.
With --no-overlay nothing appears on screen: Tk is loaded but opens no window.
"""

import json
import os
import socket
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path


def main(loader, version, *options):
    overlay = "--no-overlay" not in options
    with tempfile.TemporaryDirectory(prefix="peach-smoke-") as directory:
        work = Path(directory)
        environment = {**os.environ, "XDG_CACHE_HOME": str(work / "cache")}

        def peach(*arguments):
            result = subprocess.run(
                [loader, *arguments], env=environment, cwd=work, text=True, stdout=subprocess.PIPE
            )
            if result.returncode:
                raise SystemExit(f"peach {arguments[0]} exited {result.returncode}")
            return result.stdout.strip()

        reported = peach("--version")
        assert reported == version, f"expected version {version}, got {reported}"

        with socket.socket() as listener:
            listener.bind(("127.0.0.1", 0))
            port = listener.getsockname()[1]
        url = f"http://127.0.0.1:{port}/"
        lab = subprocess.Popen(
            [loader, "lab", "--port", str(port)], env=environment, stdout=subprocess.DEVNULL
        )
        try:
            for _ in range(100):
                try:
                    page = urllib.request.urlopen(url, timeout=1).read()
                    break
                except OSError:
                    time.sleep(0.1)
            else:
                raise SystemExit("The lab server did not start")
            recipe = {
                "version": 1,
                "authorized": True,
                "target": url,
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
                "screenshot": True,
                "output": str(work / "captures"),
                "budget": {"dwell_seconds": 3},
            }
            (work / "recipe.json").write_text(json.dumps(recipe))
            result = json.loads(peach("client", "recipe.json", *["--thumbnail"] * overlay))
        finally:
            lab.terminate()
            lab.wait()

        if overlay:
            assert result["thumbnail_frames_shown"] > 0, "the thumbnail window painted no frames"
        else:
            python = work / "cache" / "peach" / version / "bin" / "python3"
            subprocess.run([python, "-Ic", "import tkinter"], check=True)
        capture = Path(result["captures"][0]["capture"])
        title = json.loads((capture / "page.json").read_text())["title"]
        assert title and title.encode() in page, f"captured the wrong page: {title!r}"
        assert (capture / "page.png").stat().st_size > 0
        peach("analyze", str(capture), "--output", str(work / "report"))
        assert (work / "report" / "analysis.html").is_file()
        frames = f"{result['thumbnail_frames_shown']} thumbnail frames" if overlay else "no overlay"
        print(f"peach {version}: {title!r}, {frames}")


main(*sys.argv[1:])
