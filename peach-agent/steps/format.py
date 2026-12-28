# /// script
# requires-python = ">=3.11"
# dependencies = ["jsonschema==4.25.1"]
# ///
"""Write format.examples.json: what a model is shown, and how its words are read.

The agent must do both the same way as run.py, or a model's score here says nothing about it.
"""

import json
from pathlib import Path

import run

LIMIT = 6000
ANSWERS = [
    ("plain", '{"action": "click", "ref": "e3"}'),
    ("with what it expects", '{"action": "click", "ref": "e3", "expect": "the menu opens"}'),
    ("in a code fence", '```json\n{"action": "type", "ref": "e1", "text": "blue kettle"}\n```'),
    (
        "after thinking",
        '<think>Maybe {"action": "back"}?</think>{"action": "wait", "for": "settled"}',
    ),
    (
        "after some words",
        'The answer is on the page. {"action": "finish", "text": "Yes, on Friday"}',
    ),
    ("two answers, the first one counts", '{"action": "back"} {"action": "scroll", "by": "page"}'),
    ("other JSON first", '{"note": 1} {"action": "ask", "text": "Which Dr Carter?"}'),
    ("a brace that is not JSON", 'I see {this}. {"action": "select", "ref": "e2", "option": "2"}'),
    ("a point in the picture", '{"action": "click", "at": [120, 48]}'),
    ("no answer", "I would click the search box."),
    ("cut off", '{"action": "type", "ref": "e1", "te'),
    ("no action", '{"ref": "e3"}'),
]


def main():
    here = Path(__file__).resolve().parent
    prompts = []
    for step in json.loads((here / "own.json").read_text()):
        rules, page = run.write_prompt(step, LIMIT, picture=False)
        prompts.append({"step": step["id"], "page": page})
    examples = {
        "rules": rules,
        "rules_with_picture": run.write_prompt(step, LIMIT, picture=True)[0],
        "limit": LIMIT,
        "prompts": prompts,
        "answers": [{"name": n, "text": t, "read": run.read_answer(t)} for n, t in ANSWERS],
    }
    text = json.dumps(examples, indent=1, ensure_ascii=False) + "\n"
    (here / "format.examples.json").write_text(text)


if __name__ == "__main__":
    main()
