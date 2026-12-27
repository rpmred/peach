import json
import subprocess

import pytest

from peach import client, scanner
from peach.analysis import compare
from peach.cli import build_parser, main, scan_options
from peach.models import local_host, navigation_allowed, new_run_id
from peach.storage import Store
from peach.thumbnail import Thumbnail

IMAGE = "visiblev8/vv8-base@sha256:" + "a" * 64


def scan_arguments(*extra):
    return ["scan", "http://127.0.0.1:8765/", "--engine-image", IMAGE, "--authorized", *extra]


def test_scan_dwell_seconds_reaches_the_container(tmp_path):
    options = scan_options(build_parser().parse_args(scan_arguments("--dwell-seconds", "20")))
    assert options.budget.dwell_seconds == 20
    assert scan_options(build_parser().parse_args(scan_arguments())).budget.dwell_seconds == 8


def test_a_dwell_outside_the_limits_is_refused(capsys):
    assert main(scan_arguments("--dwell-seconds", "600")) == 2
    assert "dwell_seconds must be within" in capsys.readouterr().err


def test_a_scan_that_overruns_is_an_error_not_a_traceback(tmp_path, monkeypatch, capsys):
    monkeypatch.setenv("PEACH_ALLOW_CONTAINER_LOCAL", "1")
    monkeypatch.delenv("PEACH_DOCKER_CONTEXT", raising=False)
    monkeypatch.setattr(scanner.NativeDocker, "preflight", lambda self: {"family": "chromium"})

    def overrun(command, timeout, check, stdout):
        assert stdout == 2  # The container never writes to peach's stdout.
        raise subprocess.TimeoutExpired(command, timeout)

    monkeypatch.setattr(scanner.subprocess, "run", overrun)
    arguments = scan_arguments("--allow-local", "--output", str(tmp_path / "captures"))
    assert main(arguments) == 2
    failure = json.loads(capsys.readouterr().err)
    assert failure["failure"] == "EngineUnavailable"
    assert failure["message"] == "Native scanner container did not finish within 188 seconds"


async def test_an_unexpected_reply_fails_that_visit_only(tmp_path, monkeypatch):
    async def visit(recipe, target, *rest):
        if target.endswith("/bad"):
            raise KeyError("frameTree")
        return {"capture": "kept", "family": "chromium", "result": {}}

    monkeypatch.setattr(client, "capture_chromium", visit)
    recipe = tmp_path / "recipe.json"
    recipe.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "target": "http://127.0.0.1:1/bad",
                "visits": ["http://127.0.0.1:1/bad", "http://127.0.0.1:1/good"],
                "allow_hosts": ["127.0.0.1"],
                "allow_local": True,
            }
        )
    )
    result = await client.execute_recipe(recipe)
    assert (result["count"], result["failed"]) == (1, 1)
    assert result["captures"][0]["failure"] == "KeyError"
    assert result["captures"][1]["capture"] == "kept"


def test_engine_families_are_read_the_same_way_on_both_sides(tmp_path):
    def capture(family):
        store = Store(tmp_path, new_run_id())
        store.finish({"mode": "scan", "status": "captured", "engine": {"family": family}})
        return store.directory

    plain, instrumented = capture("chromium"), capture("chromium-visiblev8")
    bidi = capture("webdriver-bidi")
    for left, right in ((plain, instrumented), (instrumented, plain)):
        result = compare(left, right)
        assert result["engine_family_mismatch"] is False
        assert (result["left_engine"], result["right_engine"]) == ("chromium", "chromium")
    assert compare(plain, bidi)["right_engine"] == compare(bidi, plain)["left_engine"] == "firefox"


@pytest.mark.parametrize("host", ["0.0.0.0", "2130706433", "0x7f000001", "127.0.0.1", "10.1.2.3"])
def test_every_way_of_writing_a_local_address_is_local(host):
    assert local_host(host) is True
    assert navigation_allowed(f"http://{host}/", [host], False) is False
    assert navigation_allowed(f"http://{host}/", [host], True) is True


@pytest.mark.parametrize("host", ["example.com", "8.8.8.8", "134744072", "12345678901234"])
def test_public_addresses_are_not_local(host):
    assert local_host(host) is False


def test_doctor_finds_firefox_on_the_path(monkeypatch, capsys):
    monkeypatch.setattr("peach.cli.shutil.which", lambda name: f"/usr/bin/{name}")
    assert main(["doctor"]) == 0
    assert json.loads(capsys.readouterr().out)["local_firefox_installed"] is True


async def test_an_overlay_that_reports_no_count_does_not_fail_the_recipe():
    class Exited:
        async def communicate(self):
            return b"not a number\n", b""

    window = Thumbnail()
    window.process = Exited()
    await window.__aexit__(None, None, None)
    assert window.shown is None
