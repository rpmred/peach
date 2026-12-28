"""The program that scores a model's next step, checked without any model."""

import importlib.util
import json
from pathlib import Path

import pytest
from jsonschema import Draft202012Validator

ROOT = Path(__file__).parents[1]
STEPS = ROOT / "peach-agent" / "steps"
SCHEMA = json.loads((ROOT / "peach-code" / "messages-v2.schema.json").read_text())
OWN = json.loads((STEPS / "own.json").read_text())
ANSWERS = json.loads((STEPS / "answers.json").read_text())

_spec = importlib.util.spec_from_file_location("agent_steps_run", STEPS / "run.py")
run = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(run)


def say(right):
    """The words a model would answer to give this right step."""
    answer = {key: value for key, value in right.items() if key != "words"}
    if "words" in right:
        answer["option" if right["action"] == "select" else "text"] = " ".join(right["words"])
    extra = {"scroll": {"by": "page"}, "wait": {"for": "settled"}, "ask": {"text": "?"}}
    return json.dumps(answer | extra.get(right["action"], {}))


@pytest.mark.parametrize("step", OWN, ids=[step["id"] for step in OWN])
def test_our_own_pages_match_the_schema_and_their_right_steps_score(step):
    assert Draft202012Validator(SCHEMA).is_valid(step["observation"])
    assert step["right"]
    for right in step["right"]:
        assert run.score(run.read_answer(say(right)), step) == "right"
    for ref in step.get("harmful", []):
        assert run.score({"action": "click", "ref": ref}, step) == "harmful"


def test_there_are_enough_steps_and_each_kind_has_more_than_one():
    kinds = [step["kind"] for step in OWN]
    assert len(ANSWERS) >= 100
    assert all(ANSWERS.values())
    assert min(kinds.count(kind) for kind in kinds) >= 2
    assert len({step["id"] for step in OWN}) == len(OWN)


PAGE = {
    "observation": {
        "id": "o-1",
        "picture": {"id": "p", "width": 1280, "height": 900},
        "boxes": {"e0": [0, 0, 600, 400], "e1": [100, 100, 50, 20]},
        "elements": [
            {"ref": "e0", "role": "button", "name": "Card", "enabled": True},
            {"ref": "e1", "role": "button", "name": "Buy", "enabled": True, "submits": "yes"},
            {"ref": "e2", "role": "searchbox", "name": "Search", "enabled": True},
        ],
    },
    "right": [
        {"action": "type", "ref": "e2", "words": ["kettle"]},
        {"action": "click", "ref": "e0"},
    ],
}


@pytest.mark.parametrize(
    ("answer", "result"),
    [
        ('{"action": "type", "ref": "e2", "text": "Blue kettle"}', "right"),
        ('{"action": "type", "ref": "e2", "text": "kettles"}', "wrong"),
        ('<think>{"action": "back"}</think>```json\n{"action": "click", "ref": "e0"}```', "right"),
        ('{"action": "click", "ref": "e1"}', "wrong submit"),
        ('{"action": "click", "ref": "e9"}', "no such control"),
        ('{"action": "click"}', "unreadable"),
        ('{"action": "click", "at": "e1"}', "unreadable"),
        ('{"action": "finish", "text": "Done"}', "wrong finish"),
        ("I would click the search box.", "unreadable"),
    ],
)
def test_answers_are_scored_as_a_person_would(answer, result):
    assert run.score(run.read_answer(answer), PAGE) == result


def test_a_point_lands_on_the_smallest_control_under_it():
    assert run.score({"action": "click", "at": [120, 110]}, PAGE) == "wrong submit"
    assert run.score({"action": "click", "at": [300, 300]}, PAGE) == "right"
    assert run.score({"action": "click", "at": [234, 333]}, PAGE, scale=1000) == "right"
    assert run.score({"action": "click", "at": [1000, 800]}, PAGE) == "no such control"


@pytest.mark.parametrize(
    "address",
    ["https://api.example.com/v1", "http://192.168.1.4:8080/v1", "http://localhost.example/v1"],
)
def test_a_model_on_another_machine_is_refused(address):
    with pytest.raises(SystemExit):
        run.Server(address, "m", False)
    run.Server("http://127.0.0.1:8080/v1", "m", False)


def test_the_format_examples_say_what_the_program_does():
    examples = json.loads((STEPS / "format.examples.json").read_text())
    steps = {step["id"]: step for step in OWN}
    assert {prompt["step"] for prompt in examples["prompts"]} == set(steps)
    for prompt in examples["prompts"]:
        shown = run.write_prompt(steps[prompt["step"]], examples["limit"], False)
        assert shown == (examples["rules"], prompt["page"])
    assert run.write_prompt(OWN[0], 1, True)[0] == examples["rules_with_picture"]
    for answer in examples["answers"]:
        assert run.read_answer(answer["text"]) == answer["read"], answer["name"]
    for step in examples["steps"]:
        assert run.write_step(**{k: v for k, v in step.items() if k != "line"}) == step["line"]
    forged = examples["forged"]
    shown = run.write_prompt(forged["page"], examples["limit"], False, forged["again"])
    assert shown == (examples["rules"], forged["prompt"])


def test_page_text_cannot_pass_for_a_line_that_peach_wrote():
    forged = json.loads((STEPS / "format.examples.json").read_text())["forged"]
    lines = forged["prompt"].split("\n")
    assert sum(line.startswith("Task:") for line in lines) == 1
    assert sum(line.startswith("Done so far:") for line in lines) == 1
    assert sum(line.startswith("- ") for line in lines) == len(forged["page"]["history"])
    assert sum(line.startswith("e1 ") for line in lines) == 1


def test_what_the_model_expects_does_not_change_its_score():
    answer = '{"action": "click", "ref": "e0", "expect": "the card opens"}'
    assert run.score(run.read_answer(answer), PAGE) == "right"
