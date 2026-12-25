import json

import pytest

from peach.models import Budget, load_recipe, navigation_allowed
from peach.errors import ConfigurationError


def test_recipe_json_valid_budget_applied(tmp_path):
    specimen = tmp_path / "fixture.json"
    specimen.write_text(
        json.dumps(
            {
                "version": 1,
                "authorized": True,
                "allow_hosts": ["127.0.0.1"],
                "target": "http://127.0.0.1:8000/",
                "allow_local": True,
                "budget": {"dwell_seconds": 0.8, "command_seconds": 4, "max_requests": 12},
            }
        )
    )
    recipe = load_recipe(specimen)
    assert recipe.budget.max_requests == 12 and recipe.budget.dwell_seconds == 0.8


@pytest.mark.parametrize(
    "url", ["file:///tmp", "https://user:password@example.com", "javascript:alert(1)", "not-a-url"]
)
def test_url_input_strict(url):
    assert not navigation_allowed(url, ["127.0.0.1"], True)


def test_negative_budget_rejected():
    with pytest.raises(ConfigurationError):
        Budget(max_requests=0)
