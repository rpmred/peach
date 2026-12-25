import json
import threading

import pytest

from peach.client import chromium_executable, execute_recipe
from peach.lab import serve
from peach.models import load_recipe


async def test_slow_browser_start_is_not_held_to_the_command_limit(tmp_path):
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    path = tmp_path / "recipe.json"
    recipe = {
        "version": 1,
        "authorized": True,
        "target": f"http://127.0.0.1:{server.server_address[1]}/",
        "allow_hosts": ["127.0.0.1"],
        "allow_local": True,
        "output": str(tmp_path / "captures"),
        "budget": {"dwell_seconds": 0.5, "command_seconds": 5},
    }
    try:
        path.write_text(json.dumps(recipe))
        chrome = chromium_executable(load_recipe(path))
        if chrome is None:
            pytest.skip("An installed Chrome is required")
        slow = tmp_path / "slow-chrome"
        slow.write_text(f'#!/bin/sh\nsleep 6\nexec "{chrome}" "$@"\n')
        slow.chmod(0o755)
        path.write_text(json.dumps({**recipe, "browser_executable": str(slow)}))
        result = await execute_recipe(path)
    finally:
        server.shutdown()
        server.server_close()
        thread.join()
    assert result["count"] == 1
