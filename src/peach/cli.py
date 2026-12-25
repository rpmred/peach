from __future__ import annotations

import argparse
import asyncio
import json
import sys
from pathlib import Path

from . import __version__
from .errors import PeachError
from .models import Budget, CaptureOptions


def build_parser():
    parser = argparse.ArgumentParser(
        prog="peach", description="Browser detector evidence, not undetectability certification"
    )
    parser.add_argument("--version", action="version", version=__version__)
    commands = parser.add_subparsers(dest="command", required=True)
    client = commands.add_parser(
        "client", help="Authorized read-only native browser snapshot recipe"
    )
    client.add_argument("recipe", type=Path)
    client.add_argument(
        "--thumbnail",
        action="store_true",
        help="Float a tiny live view of the page while it loads (Chromium only)",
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
    analysis = commands.add_parser("analyze", help="Offline analysis only")
    analysis.add_argument("capture", type=Path)
    analysis.add_argument("--output", type=Path)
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
    lab = commands.add_parser("lab", help="Explicitly exposed authorized loopback pages")
    lab.add_argument("--port", type=int, default=8765)
    doctor = commands.add_parser(
        "doctor", help="Report native execution prerequisites without launching Chrome"
    )
    doctor.add_argument("--engine-image")
    doctor.add_argument("--remote-docker-context", default="")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    try:
        if args.command == "client":
            from .client import execute_recipe

            result = asyncio.run(execute_recipe(args.recipe, args.thumbnail))
        elif args.command == "scan":
            from .scanner import execute

            options = CaptureOptions(
                args.target,
                args.output,
                args.authorized,
                args.allow_host
                or [
                    __import__("urllib.parse", fromlist=["urlsplit"]).urlsplit(args.target).hostname
                ],
                args.dwell_seconds,
                args.allow_local,
                args.screenshot,
                Budget(),
            )
            result = execute(options, args.engine_image, args.remote_docker_context)
        elif args.command == "analyze":
            from .analysis import analyze

            result = analyze(args.capture, args.output)
        elif args.command == "compare":
            from .analysis import compare

            result = compare(args.left, args.right, args.output)
        elif args.command == "differential":
            from .analysis import differential

            result = differential(args.left, args.right, args.output)
        elif args.command == "lab":
            if not 0 < args.port < 65536:
                raise ValueError("Lab port 1..65535")
            from .lab import serve

            server = serve(port=args.port)
            try:
                print(f"http://127.0.0.1:{args.port}/", flush=True)
                server.serve_forever()
            except KeyboardInterrupt:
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
                ).exists(),
                "visible_v8_native_only_unless_explicit_engine": True,
            }
            if args.engine_image:
                from .engine import NativeDocker

                result["native_engine"] = NativeDocker(
                    args.engine_image, args.remote_docker_context
                ).preflight()
        print(json.dumps(result, ensure_ascii=True, indent=2, default=str))
        return_code = 0
    except (PeachError, ValueError, KeyError, json.JSONDecodeError, OSError) as failure:
        result = {"failure": type(failure).__name__, "message": str(failure)}
        print(json.dumps(result), file=sys.stderr)
        return_code = 2
    return return_code


if __name__ == "__main__":
    raise SystemExit(main())
