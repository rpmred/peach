import importlib.util
import json
import threading

import pytest

from peach.cli import main
from peach.client import chromium_executable, execute_recipe
from peach.lab import serve
from peach.models import load_recipe
from peach.thumbnail import Thumbnail


@pytest.fixture
def recipe(tmp_path):
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()

    def write(**extra):
        path = tmp_path / "recipe.json"
        path.write_text(
            json.dumps(
                {
                    "version": 1,
                    "authorized": True,
                    "target": f"http://127.0.0.1:{server.server_address[1]}/",
                    "allow_hosts": ["127.0.0.1"],
                    "allow_local": True,
                    "screenshot": False,
                    "output": str(tmp_path / "captures"),
                    "budget": {"dwell_seconds": 1.5},
                    **extra,
                }
            )
        )
        return path

    yield write
    server.shutdown()
    server.server_close()
    thread.join()


async def needs_window(path):
    if importlib.util.find_spec("_tkinter") is None:
        pytest.skip("This Python has no tkinter")
    if chromium_executable(load_recipe(path)) is None:
        pytest.skip("An installed Chrome is required")


async def test_window_paints_the_loading_page(recipe):
    # Long enough for a busy machine to paint: at 1.5 seconds an Intel Mac runner
    # once reached the end of the visit before the browser had sent its first frame.
    path = recipe(budget={"dwell_seconds": 6})
    await needs_window(path)
    try:
        result = await execute_recipe(path, thumbnail=True)
    except Exception as error:
        if "no display" in str(error):
            pytest.skip("No display")
        raise
    assert result["thumbnail_frames_shown"] > 0
    with open(f"{result['captures'][0]['capture']}/cdp-commands.json") as file:
        methods = [entry["method"] for entry in json.load(file)]
    assert methods.index("Page.startScreencast") < methods.index("Page.navigate")


async def test_closing_the_window_does_not_stop_the_capture(recipe, monkeypatch):
    path = recipe()
    await needs_window(path)
    attach = Thumbnail.attach

    async def attach_then_close(self, socket):
        self.process.kill()
        await self.process.wait()
        await attach(self, socket)

    monkeypatch.setattr(Thumbnail, "attach", attach_then_close)
    try:
        result = await execute_recipe(path, thumbnail=True)
    except Exception as error:
        if "no display" in str(error):
            pytest.skip("No display")
        raise
    assert result["count"] == 1
    assert result["thumbnail_frames_shown"] == 0


async def test_no_thumbnail_commands_unless_asked(recipe):
    path = recipe()
    if chromium_executable(load_recipe(path)) is None:
        pytest.skip("An installed Chrome is required")
    result = await execute_recipe(path)
    assert "thumbnail_frames_shown" not in result
    with open(f"{result['captures'][0]['capture']}/cdp-commands.json") as file:
        assert not any("creencast" in entry["method"] for entry in json.load(file))


def test_firefox_thumbnail_is_refused(recipe, capsys):
    assert main(["client", str(recipe(engine_family="firefox")), "--thumbnail"]) == 2
    assert "Chromium" in capsys.readouterr().err
