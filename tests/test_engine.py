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
