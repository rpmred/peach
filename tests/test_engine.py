import pytest

from peach.engine import NativeDocker, validate_architecture
from peach.errors import EngineUnavailable


def test_no_emulation_or_mutable_tags():
    with pytest.raises(EngineUnavailable):
        validate_architecture("arm64", "x86_64", "amd64", "linux")
    with pytest.raises(EngineUnavailable):
        NativeDocker("visiblev8/vv8-base:latest")


def test_digest_namespace_and_display_limits(tmp_path):
    image = "visiblev8/vv8-base@sha256:" + "a" * 64
    engines = NativeDocker(image, "remote-pilot")
    args = engines.arguments(tmp_path, False)
    assert "--shm-size=2g" in args
    assert "capt-drop-all" not in args
    for name in ["/work/data", "/root/.ssh"]:
        assert name not in args


@pytest.mark.asyncio
async def test_firefox_explicit_engine_failure():
    from peach.bidi import endpoint

    with pytest.raises(EngineUnavailable):
        await endpoint(1, 0.05)


def test_preflight_asks_the_daemon_both_questions_at_once(monkeypatch):
    import json
    import threading
    import time

    image = "visiblev8/vv8-base@sha256:" + "a" * 64
    engine = NativeDocker(image)
    running = []
    most = []
    lock = threading.Lock()

    def answer(*args):
        with lock:
            running.append(args[0])
            most.append(len(running))
        time.sleep(0.2)
        with lock:
            running.remove(args[0])
        if args[0] == "info":
            return json.dumps({"Architecture": "x86_64", "OSType": "linux"})
        return json.dumps([{"RepoDigests": [image], "Architecture": "amd64"}])

    monkeypatch.setattr(engine, "docker_result", answer)
    monkeypatch.setattr("peach.engine.platform.machine", lambda: "x86_64")
    report = engine.preflight()
    assert max(most) == 2
    assert report["daemon_architecture"] == "x86_64" and report["container_architecture"] == "amd64"


def test_a_failed_daemon_query_is_still_a_preflight_failure(monkeypatch):
    import subprocess

    engine = NativeDocker("visiblev8/vv8-base@sha256:" + "a" * 64)

    def fail(*args):
        raise subprocess.CalledProcessError(1, "docker")

    monkeypatch.setattr(engine, "docker_result", fail)
    with pytest.raises(EngineUnavailable, match="CalledProcessError"):
        engine.preflight()
