import asyncio
import json

import pytest

from peach import client
from peach.cli import main
from peach.errors import CDPError
from peach.models import Budget, ClientRecipe

VALID = {
    "version": 1,
    "authorized": True,
    "target": "http://127.0.0.1:1/",
    "allow_hosts": ["127.0.0.1"],
    "allow_local": True,
}


@pytest.mark.parametrize(
    ("name", "text", "expected"),
    [
        ("recipe.yaml", "version: 1\n  target: [unclosed\n", "not valid YAML"),
        ("recipe.json", '{"version": 1,', "not valid JSON"),
        ("recipe.json", json.dumps({**VALID, "budget": {"dwell": 3}}), "Unknown budget field: dwell"),
        ("recipe.json", json.dumps({**VALID, "engine_family": ["chromium"]}), "Chromium or Firefox"),
        ("recipe.yaml", "\xff\xfe", "not valid"),
    ],
)
def test_a_malformed_recipe_is_a_configuration_error_not_a_traceback(
    tmp_path, capsys, name, text, expected
):
    path = tmp_path / name
    path.write_bytes(text.encode("latin-1"))
    assert main(["client", str(path)]) == 2
    failure = json.loads(capsys.readouterr().err.strip().splitlines()[-1])
    assert failure["failure"] == "ConfigurationError"
    assert expected in failure["message"]


async def test_a_visit_over_its_overall_limit_says_so(tmp_path, monkeypatch):
    if client.chromium_executable(type("Recipe", (), {"browser_executable": ""})()) is None:
        pytest.skip("An installed Chrome is required")

    async def never(*args, **kwargs):
        await asyncio.sleep(60)

    monkeypatch.setattr(client, "capture", never)
    monkeypatch.setattr(client, "visit_limit", lambda budget: 0.3)
    recipe = ClientRecipe(
        **{**VALID, "output": str(tmp_path), "screenshot": False, "budget": Budget()}
    )
    with pytest.raises(CDPError, match="overall limit of 0.3 seconds"):
        await client.capture_chromium(recipe, recipe.target)


def test_offline_commands_start_without_the_browser_machinery():
    import subprocess
    import sys
    from pathlib import Path

    source = str(Path(__file__).parents[1] / "src")
    program = (
        "import sys; sys.path.insert(0, sys.argv[1]); import peach.cli; "
        "print(sorted(name for name in ('asyncio', 'yaml', 'websockets') if name in sys.modules))"
    )
    loaded = subprocess.run(
        [sys.executable, "-c", program, source], capture_output=True, text=True, check=True
    )
    assert loaded.stdout.strip() == "[]"
