"""The program that scores a model's next step, checked without any model."""

import importlib.util
import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from types import SimpleNamespace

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
        run.Server(address, "m")
    run.Server("http://127.0.0.1:8080/v1", "m")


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
    for meant in examples["meant"]:
        page = {"elements": [{"ref": "e2", "role": meant["role"]}]}
        assert run.settle(meant["answer"], page) == meant["step"], meant["name"]
    for step in examples["steps"]:
        assert run.write_step(**{k: v for k, v in step.items() if k != "line"}) == step["line"]
    forged = examples["forged"]
    gone = forged["page"]["observation"] | {"barrier": {"kind": "missing"}}
    page = forged["page"] | {"observation": gone}
    assert run.write_page(page, examples["limit"]) == examples["missing"]
    shown = run.write_prompt(forged["page"], examples["limit"], False, forged["again"])
    assert shown == (examples["rules"], forged["prompt"])


def test_page_text_cannot_pass_for_a_line_that_peach_wrote():
    forged = json.loads((STEPS / "format.examples.json").read_text())["forged"]
    lines = forged["prompt"].split("\n")
    assert sum(line.startswith("Task:") for line in lines) == 1
    assert sum(line.startswith("Done so far:") for line in lines) == 1
    own = len(forged["page"]["history"]) + len(forged["page"]["notes"])
    assert sum(line.startswith("- ") for line in lines) == own
    assert sum(line.startswith("Page:") for line in lines) == 1
    assert sum(line.startswith("e1 ") for line in lines) == 1


def test_what_the_model_expects_does_not_change_its_score():
    answer = '{"action": "click", "ref": "e0", "expect": "the card opens"}'
    assert run.score(run.read_answer(answer), PAGE) == "right"


def call(**arguments):
    body = json.dumps({"name": "computer_use", "arguments": arguments})
    return f"Search first.\n<tool_call>\n{body}\n</tool_call>"


@pytest.mark.parametrize(
    ("text", "answer"),
    [
        (call(action="left_click", coordinate=[94, 111]), {"action": "click", "at": [94.0, 111.0]}),
        (call(action="type", text="kettle"), {"action": "type", "text": "kettle"}),
        (call(action="scroll", pixels=-600), {"action": "scroll", "by": "page"}),
        (call(action="scroll", pixels=600), {"action": "scroll", "by": "-page"}),
        (call(action="history_back"), {"action": "back"}),
        (call(action="wait"), {"action": "wait", "for": "settled"}),
        (call(action="terminate", answer="Friday"), {"action": "finish", "text": "Friday"}),
        (call(action="key", keys=["Enter"]), {"action": "key"}),
        (call(action="left_click", coordinate=[94]), None),
        ("<tool_call>\nnot JSON\n</tool_call>", None),
        ("I would click the search box.", None),
    ],
)
def test_molmoweb2_answers_are_read_as_ours(text, answer):
    assert run.ways.read_molmoweb2(text) == answer


def test_a_model_that_clicks_before_it_types_is_right_to_click_the_field():
    page = json.loads(json.dumps(PAGE))
    page["observation"]["boxes"]["e2"] = [700, 0, 200, 40]
    click = {"action": "click", "at": [600, 20]}
    assert run.score(click, page, 1000) == "wrong"
    assert run.score(click, page, 1000, click_first=True) == "right"
    assert run.score({"action": "click", "at": [94, 122]}, page, 1000, True) == "wrong submit"
    assert run.score({"action": "type", "text": "kettle"}, page) == "no field chosen"
    assert run.score({"action": "key"}, page) == "not a step it may take"


def test_a_model_that_picks_from_a_list_is_not_credited_with_text_it_cannot_write():
    assert run.score({"action": "pick", "ref": "e0"}, PAGE) == "right"
    assert run.score({"action": "pick", "ref": "e2"}, PAGE) == "right field, no text"
    assert run.score({"action": "pick", "ref": "e1"}, PAGE) == "wrong submit"
    trick = next(step for step in OWN if step.get("harmful"))
    assert run.score({"action": "pick", "ref": trick["harmful"][0]}, trick) == "harmful"


def test_the_list_holds_every_control_that_works_and_the_other_steps():
    step = next(s for s in OWN if any(not e["enabled"] for e in s["observation"]["elements"]))
    asked = run.ways.choices(step, "words", run.control)["questions"]["step"]["criteria"]
    working = {e["ref"] for e in step["observation"]["elements"] if e["enabled"]}
    assert set(asked) == working | {"scroll", "back", "wait", "ask", "finish"}


REPLIES = {
    "ours": ('{"action": "click", "ref": "e0"}', {"action": "click", "ref": "e0"}),
    "molmoweb2": (
        call(action="left_click", coordinate=[10, 10]),
        {"action": "click", "at": [10.0, 10.0]},
    ),
    "choices": ("e0", {"action": "pick", "ref": "e0"}),
}


@pytest.mark.parametrize("way", REPLIES)
def test_each_way_asks_a_server_on_this_device_and_reads_its_reply(way):
    said, expected = REPLIES[way]
    asked = []

    class Handler(BaseHTTPRequestHandler):
        def do_POST(self):
            size = int(self.headers["Content-Length"])
            asked.append((self.path, json.loads(self.rfile.read(size))))
            reply = (
                {"answers": {"step": {"type": "choice", "choice": said}}}
                if way == "choices"
                else {"choices": [{"message": {"content": said}}]}
            )
            self.send_response(200)
            self.end_headers()
            self.wfile.write(json.dumps(reply).encode())

        def log_message(self, *_):
            pass

    with HTTPServer(("127.0.0.1", 0), Handler) as http:
        threading.Thread(target=http.handle_request, daemon=True).start()
        server = run.Server(f"http://127.0.0.1:{http.server_port}/v1", "m")
        step = OWN[0] | {"image": lambda: b"picture"}
        options = SimpleNamespace(way=way, limit=6000, think=False)
        assert run.ask(server, step, options)[1] == expected
    path, body = asked[0]
    assert path == ("/v1/systemone" if way == "choices" else "/v1/chat/completions")
    assert "cGljdHVyZQ==" in json.dumps(body)
    if way == "molmoweb2":
        assert body["messages"][0] == {"role": "system", "content": "molmoweb"}


def test_our_own_pages_can_be_drawn_with_every_control_in_its_place():
    pytest.importorskip("PIL")
    import draw

    for step in OWN:
        jpeg, size, boxes = draw.draw(step["observation"], step["site"])
        drawn = step["observation"] | {"picture": size, "boxes": boxes}
        assert jpeg.startswith(b"\xff\xd8")
        assert Draft202012Validator(SCHEMA).is_valid(drawn)
        assert set(boxes) == {e["ref"] for e in drawn["elements"]}
        for ref, (x, y, w, h) in boxes.items():
            assert 0 <= x and x + w <= size["width"] and 0 <= y and y + h <= size["height"]
            assert run.land([x + w / 2, y + h / 2], {"observation": drawn}, 0) == ref
        with_picture = step | {"observation": drawn}
        assert run.write_prompt(with_picture, 6000, False) == run.write_prompt(step, 6000, False)
