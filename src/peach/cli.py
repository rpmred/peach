from __future__ import annotations

import argparse
import json
import shutil
import signal
import sys
import threading
from pathlib import Path

from . import __version__
from .errors import PeachError

SCAN_LIMITS = ("max_requests", "max_body_bytes", "max_total_bytes", "max_trace_bytes")


def build_parser():
    parser = argparse.ArgumentParser(
        prog="peach", description="Browser detector evidence, not undetectability certification"
    )
    parser.add_argument("--version", action="version", version=__version__)
    commands = parser.add_subparsers(dest="command", required=True)
    setup = commands.add_parser("companion", help="Locate or connect the Chrome side panel")
    setup.add_argument("extension_id", nargs="?")
    client = commands.add_parser(
        "client", help="Authorized read-only native browser snapshot recipe"
    )
    client.add_argument("recipe", type=Path)
    client.add_argument(
        "--thumbnail",
        action="store_true",
        help="Float a tiny live view of the page while it loads (Chromium only)",
    )
    client.add_argument(
        "--replay",
        type=Path,
        metavar="CAPTURE",
        help="Answer every request from this earlier capture instead of the network",
    )
    scan = commands.add_parser(
        "scan", help="Native VisibleV8 scan in strictly native Linux/amd64 Docker"
    )
    scan.add_argument("target")
    scan.add_argument("--engine-image", required=True)
    scan.add_argument("--authorized", action="store_true", required=True)
    scan.add_argument("--allow-host", action="append", default=[])
    scan.add_argument("--remote-docker-context", default="")
    scan.add_argument("--allow-local", action="store_true")
    scan.add_argument("--output", type=Path, default=Path("captures"))
    scan.add_argument("--screenshot", action="store_true")
    scan.add_argument("--dwell-seconds", type=float, default=8.0)
    for limit in SCAN_LIMITS:
        scan.add_argument(
            f"--{limit.replace('_', '-')}",
            type=int,
            help=f"Budget for this scan; see {limit} in a recipe's budget",
        )
    analysis = commands.add_parser("analyze", help="Offline analysis only")
    analysis.add_argument("capture", type=Path)
    analysis.add_argument("--output", type=Path)
    analysis.add_argument("--history", type=Path, help="Local script history directory")
    analysis.add_argument("--denylist", type=Path, help="Trusted list of malicious SHA-256 hashes")
    comparison = commands.add_parser(
        "compare", help="Engine-family aware capture provenance comparison"
    )
    comparison.add_argument("left", type=Path)
    comparison.add_argument("right", type=Path)
    comparison.add_argument("--output", type=Path)
    diff = commands.add_parser(
        "differential", help="Compare clean and hooked loopback lab captures"
    )
    diff.add_argument("left", type=Path)
    diff.add_argument("right", type=Path)
    diff.add_argument("--output", type=Path)
    listing = commands.add_parser("runs", help="List the runs in a captures directory")
    listing.add_argument("directory", type=Path, nargs="?", default=Path("captures"))
    lab = commands.add_parser("lab", help="Explicitly exposed authorized loopback pages")
    lab.add_argument("--port", type=int, default=8765)
    lab.add_argument(
        "--host",
        default="127.0.0.1",
        help="Address to listen on. A scan's container reaches the lab through the Docker "
        "bridge, which needs 0.0.0.0; the default is reachable from this machine only",
    )
    doctor = commands.add_parser(
        "doctor", help="Report native execution prerequisites without launching Chrome"
    )
    doctor.add_argument("--engine-image")
    doctor.add_argument("--remote-docker-context", default="")
    return parser


class Interrupted(Exception):
    """Peach was told to stop by a signal."""

    def __init__(self, number):
        super().__init__(f"Stopped by {signal.Signals(number).name}")
        self.number = number


def _interrupt(number, _frame):
    raise Interrupted(number)


def run(coroutine):
    """asyncio.run, with SIGTERM and SIGHUP cancelling the work the way Ctrl-C does.

    Cancelling lets each visit stop its browser and remove its profile. Left to the
    default action, peach would die and leave both behind: the browser runs in a
    session of its own and does not get the signal.
    """
    # Imported here, with the browser code that needs it: --version, analyze and the
    # other offline commands start without loading asyncio.
    import asyncio

    received = []

    async def guarded():
        loop = asyncio.get_running_loop()
        task = asyncio.current_task()

        def cancel(number):
            received.append(number)
            task.cancel()

        for number in (signal.SIGTERM, signal.SIGHUP):
            loop.add_signal_handler(number, cancel, number)
        return await coroutine

    try:
        return asyncio.run(guarded())
    except asyncio.CancelledError:
        if received:
            raise Interrupted(received[0]) from None
        raise


def main(argv=None):
    args = build_parser().parse_args(argv)
    # Signal handlers belong to the main thread; elsewhere the defaults stay.
    restore = {}
    if threading.current_thread() is threading.main_thread():
        restore = {
            number: signal.signal(number, _interrupt) for number in (signal.SIGTERM, signal.SIGHUP)
        }
    try:
        return dispatch(args)
    except (KeyboardInterrupt, Interrupted) as stop:
        number = getattr(stop, "number", signal.SIGINT)
        result = {"failure": "Interrupted", "message": f"Stopped by {signal.Signals(number).name}"}
        print(json.dumps(result), file=sys.stderr)
        return 128 + number
    finally:
        for number, handler in restore.items():
            signal.signal(number, handler)


def scan_options(args):
    from urllib.parse import urlsplit

    from .models import Budget, CaptureOptions

    return CaptureOptions(
        args.target,
        args.output,
        args.authorized,
        args.allow_host or [urlsplit(args.target).hostname],
        args.dwell_seconds,
        args.allow_local,
        args.screenshot,
        # The container reads its dwell from the budget. Left at the default here,
        # --dwell-seconds was accepted and then ignored.
        Budget(
            dwell_seconds=args.dwell_seconds,
            **{name: getattr(args, name) for name in SCAN_LIMITS if getattr(args, name)},
        ),
    )


def dispatch(args):
    import sqlite3

    try:
        if args.command == "companion":
            from .companion import install

            result = install(args.extension_id)
        elif args.command == "client":
            from .client import execute_recipe

            result = run(execute_recipe(args.recipe, args.thumbnail, args.replay))
        elif args.command == "scan":
            from .scanner import execute

            result = execute(scan_options(args), args.engine_image, args.remote_docker_context)
        elif args.command == "analyze":
            from .analysis import analyze

            result = analyze(
                args.capture, args.output, history=args.history, denylist=args.denylist
            )
        elif args.command == "compare":
            from .analysis import compare

            result = compare(args.left, args.right, args.output)
        elif args.command == "differential":
            from .analysis import differential

            result = differential(args.left, args.right, args.output)
        elif args.command == "runs":
            from .analysis import runs

            result = runs(args.directory)
        elif args.command == "lab":
            if not 0 < args.port < 65536:
                raise ValueError("Lab port 1..65535")
            from .lab import serve

            server = serve(host=args.host, port=args.port)
            try:
                print(f"http://{args.host}:{args.port}/", flush=True)
                server.serve_forever()
            except (KeyboardInterrupt, Interrupted):
                pass
            finally:
                server.shutdown()
                server.server_close()
            result = {"lab_stopped": True}
        else:
            result = {
                "python_driver": "raw async CDP WebSocket",
                "playwright": False,
                "local_firefox_installed": Path(
                    "/Applications/Firefox.app/Contents/MacOS/firefox"
                ).exists()
                or bool(shutil.which("firefox")),
                "visible_v8_native_only_unless_explicit_engine": True,
            }
            if args.engine_image:
                from .engine import NativeDocker

                result["native_engine"] = NativeDocker(
                    args.engine_image, args.remote_docker_context
                ).preflight()
        print(json.dumps(result, ensure_ascii=True, indent=2, default=str))
        return_code = 0
        if args.command == "client":
            # The visits that worked are reported above; the ones that did not still fail the run.
            for item in result["captures"]:
                if "failure" in item:
                    failure = {key: item[key] for key in ("failure", "message", "target")}
                    print(json.dumps(failure), file=sys.stderr)
                    return_code = 2
    except (PeachError, ValueError, KeyError, sqlite3.Error, OSError) as failure:
        result = {"failure": type(failure).__name__, "message": str(failure)}
        print(json.dumps(result), file=sys.stderr)
        return_code = 2
    return return_code


if __name__ == "__main__":
    raise SystemExit(main())
