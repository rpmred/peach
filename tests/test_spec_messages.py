"""The spec, its schemas and its examples must agree, so no side can change the format alone."""

import json
import re
from pathlib import Path

import pytest
from jsonschema import Draft202012Validator

CODE = Path(__file__).parents[1] / "peach-code"
SCHEMA = json.loads((CODE / "messages-v2.schema.json").read_text())
MODEL_SCHEMA = json.loads((CODE / "model-v2.schema.json").read_text())
CASES = json.loads((CODE / "messages-v2.examples.json").read_text())
VALIDATOR = Draft202012Validator(SCHEMA)
MODEL_VALIDATOR = Draft202012Validator(MODEL_SCHEMA)


def spec_messages():
    """Every JSON message written out in the spec, with the number of its block."""
    spec = (CODE / "spec-v2-draft.md").read_text()
    for number, block in enumerate(re.findall(r"```json\n(.*?)```", spec, re.S), 1):
        try:
            values = [json.loads(block)]
        except json.JSONDecodeError:
            values = [json.loads(line) for line in block.strip().splitlines()]
        for value in values:
            if "type" in value:  # a block without one shows part of a message
                yield pytest.param(value, id=f"block {number}: {value['type']}")


def test_the_schema_is_itself_valid():
    Draft202012Validator.check_schema(SCHEMA)
    Draft202012Validator.check_schema(MODEL_SCHEMA)


def test_the_schema_covers_every_message_the_spec_shows():
    shown = {case.values[0]["type"] for case in spec_messages()}
    assert shown <= set(SCHEMA["$defs"])
    assert len(shown) >= 24


@pytest.mark.parametrize("message", spec_messages())
def test_each_message_in_the_spec_matches_the_schema(message):
    assert [error.message for error in VALIDATOR.iter_errors(message)] == []


@pytest.mark.parametrize("case", CASES, ids=[case["name"] for case in CASES])
def test_each_shared_example_is_accepted_or_refused_as_it_says(case):
    assert VALIDATOR.is_valid(case["message"]) is case["valid"]


def test_the_examples_cover_refusals_as_well_as_acceptances():
    assert sum(case["valid"] for case in CASES) >= 20
    assert sum(not case["valid"] for case in CASES) >= 18
    assert len({case["name"] for case in CASES}) == len(CASES)


def test_model_adapter_schema_accepts_and_rejects_correctly():
    valid_ask = {
        "type": "askModel",
        "observation": "o-1",
        "task": "Find the price",
        "rules": "Answer with one JSON object.",
        "prompt": "Page: Shop",
        "steps_left": 5,
    }
    valid_answer = {
        "type": "modelAnswer",
        "observation": "o-1",
        "text": '{"action": "back"}',
    }
    assert MODEL_VALIDATOR.is_valid(valid_ask)
    assert MODEL_VALIDATOR.is_valid(valid_answer)
    assert not MODEL_VALIDATOR.is_valid({"type": "askModel", "observation": "o-1"})
    assert not MODEL_VALIDATOR.is_valid({"type": "modelAnswer", "observation": "o-1"})
