"""Hosted-runner acquisition failures must be distinct from smoke-test failures."""

import json
import os
import subprocess
from pathlib import Path

import pytest

LOADER = Path(__file__).parents[1] / "loader"


@pytest.mark.parametrize(
    "change,attempt,head,retry",
    [
        ({}, 1, "current", True),
        ({}, 4, "current", True),
        ({}, 5, "current", False),
        ({}, 1, "newer", False),
        ({"conclusion": "failure"}, 1, "current", False),
        ({"steps": [{"name": "Set up job"}]}, 1, "current", False),
        ({"runner_name": "assigned"}, 1, "current", False),
        ({"name": "find"}, 1, "current", False),
    ],
)
def test_retry_only_unassigned_mac(tmp_path, change, attempt, head, retry):
    gh = tmp_path / "gh"
    gh.write_text("""#!/bin/sh
case "$*" in
    "api repos/example/peach/actions/runs/42/attempts/$ATTEMPT/jobs") cat jobs.json ;;
    "api repos/example/peach/commits/main --jq .sha") echo "$HEAD_SHA" ;;
    "run rerun 42") touch reran ;;
    *) echo "Unexpected gh call: $*" >&2; exit 1 ;;
esac
""")
    gh.chmod(0o700)
    job = dict(name="check", conclusion="cancelled", steps=[], runner_name="")
    job.update(change)
    (tmp_path / "jobs.json").write_text(json.dumps({"jobs": [job]}))
    subprocess.run(
        [LOADER / "retry-apple-silicon.sh", "42", str(attempt), "current"],
        cwd=tmp_path,
        env={
            **os.environ,
            "PATH": f"{tmp_path}:{os.environ['PATH']}",
            "GH_REPO": "example/peach",
            "HEAD_SHA": head,
            "ATTEMPT": str(attempt),
        },
        check=True,
    )
    assert (tmp_path / "reran").exists() is retry


def test_failed_download_cannot_demote_an_apple_release(tmp_path):
    # Stub the complete toolchain. This must never start Chrome, even on an ARM Mac.
    for name, script in {
        "uname": "echo Darwin arm64",
        "python3": "touch smoke; exit 1",
        "gh": 'echo "$1 $2" >>calls; exit 1',
    }.items():
        tool = tmp_path / name
        tool.write_text("#!/bin/sh\n" + script + "\n")
        tool.chmod(0o700)
    result = subprocess.run(
        [LOADER / "check-apple-silicon.sh", "0.19"],
        cwd=tmp_path,
        env={
            **os.environ,
            "PATH": f"{tmp_path}:{os.environ['PATH']}",
            "PEACH_CHROMIUM": str(tmp_path / "python3"),
        },
    )
    assert result.returncode != 0
    assert (tmp_path / "calls").read_text().splitlines() == ["release download"]
    assert not (tmp_path / "smoke").exists()


@pytest.mark.parametrize(
    "exit_code,expected", [(0, "Checked on Apple Silicon."), (1, "--prerelease")]
)
def test_native_verdict_requires_a_completed_smoke_attempt(tmp_path, exit_code, expected):
    for name, script in {
        "uname": "echo Darwin arm64",
        "python3": """test -f "${PEACH_URL#file://}/peach-Darwin-arm64.tgz" || exit 2
echo smoke >>attempts
exit "$SMOKE_EXIT"
""",
        "gh": """case "$2" in
download) for directory in "$@"; do :; done
          touch "$directory/peach" "$directory/peach-Darwin-arm64.tgz" ;;
view) echo "Original notes" ;;
edit) echo "$*" >verdict ;;
*) exit 1 ;;
esac
""",
    }.items():
        tool = tmp_path / name
        tool.write_text("#!/bin/sh\nset -eu\n" + script + "\n")
        tool.chmod(0o700)
    result = subprocess.run(
        [LOADER / "check-apple-silicon.sh", "0.19"],
        cwd=tmp_path,
        env={
            **os.environ,
            "PATH": f"{tmp_path}:{os.environ['PATH']}",
            "PEACH_CHROMIUM": str(tmp_path / "python3"),
            "SMOKE_EXIT": str(exit_code),
        },
    )
    assert result.returncode == exit_code
    assert (tmp_path / "attempts").read_text().splitlines() == ["smoke"] * (1 + exit_code)
    assert expected in (tmp_path / "verdict").read_text()
