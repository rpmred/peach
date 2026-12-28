# /// script
# requires-python = ">=3.11"
# dependencies = ["pyarrow==22.0.0", "lxml==6.0.2", "pillow==12.0.0"]
# ///
"""Turn saved public web pages into steps: an observation, and what a person did next.

The pages come from Multimodal-Mind2Web. They belong to other people, so they are written to
a folder outside this repository. Nothing here opens a browser or visits a site.
"""

import argparse
import hashlib
import io
import json
import random
import re
import sys
from collections import Counter
from html import unescape
from pathlib import Path

import pyarrow.parquet as parquet
from lxml import html
from PIL import Image

CACHE = Path.home() / ".cache" / "peach-steps"
SCREEN_HEIGHT = 900
MAX_ELEMENTS = 200
MAX_TEXTS = 400
MAX_CHARS = 500

NATIVE = {
    "a": "link",
    "button": "button",
    "select": "combobox",
    "textarea": "textbox",
    "input": "textbox",
    "label": "label",
    "summary": "button",
    "option": "option",
}
INPUT_ROLES = {
    "button": "button",
    "submit": "button",
    "image": "button",
    "reset": "button",
    "checkbox": "checkbox",
    "radio": "radio",
    "range": "slider",
    "search": "searchbox",
}
ACTION_ROLES = {
    "button", "link", "checkbox", "radio", "tab", "menuitem", "option", "switch", "combobox",
    "textbox", "searchbox", "slider", "menuitemcheckbox", "menuitemradio", "treeitem", "spinbutton",
}  # fmt: skip
# Some of the pages were saved while signed in to the data set's own test account.
SIGNED_IN = re.compile(
    r"sign ?out|log ?out|buckeye\.foobar|\bJames Smith\b|^(hi|hello|welcome back),? James|^James$",
    re.I,
)
TEXT_TAGS = {"h1", "h2", "h3", "h4", "h5", "h6", "p", "li", "td", "th", "dt", "dd", "figcaption"}


def clean(text):
    # Some saved names still hold the data set's own markup, such as <text backend_node_id="1">.
    text = unescape(re.sub(r"</?\w+[^<>]*>", " ", unescape(text or "")))
    return re.sub(r"\s+", " ", text).strip()[:MAX_CHARS]


def write_done(line):
    """A finished step, written the way our own pages write it: click "Search"."""
    parts = re.fullmatch(r"\[[^\]]*\]\s*(.*?)\s*-> (\w+)(?::\s*(.*))?", clean(line))
    if not parts:
        return clean(line)
    name, action, value = parts.groups()
    return f'{action.lower()} "{name}"' + (f": {value}" if value else "")


def read_candidates(row):
    """Every visible node, by id. Only these have a position, so only these are shown."""
    found = {}
    for raw in row["pos_candidates"] + row["neg_candidates"]:
        node = json.loads(raw)
        attributes = json.loads(node["attributes"])
        box = [float(part) for part in attributes["bounding_box_rect"].split(",")]
        if box[2] > 1 and box[3] > 1 and box[0] >= 0 and box[1] >= 0:
            found[node["backend_node_id"]] = {"tag": node["tag"], "box": box, **attributes}
    return found


def role_of(node):
    if node.get("role") in ACTION_ROLES:
        return node["role"]
    if node["tag"] == "input":
        return INPUT_ROLES.get(node.get("type", ""), "textbox")
    return NATIVE.get(node["tag"])


def name_of(node, element):
    text = clean(element.text_content()) if element is not None else ""
    pictures = [clean(i.get("alt")) for i in element.iter("img")] if element is not None else []
    options = (
        node.get("aria_label"), text, node.get("alt"), *pictures, node.get("placeholder"),
        node.get("title"), node.get("value") if role_of(node) == "button" else "", node.get("name"),
    )  # fmt: skip
    return next((clean(option) for option in options if clean(option)), "")


def group_of(i, twins, by_id, family):
    """What a control belongs to, when others share its role and name: "April 2023" for a day."""
    # The largest part of the page that holds this one and none of its twins.
    whole = None
    for parent in family[i]:
        if parent is None or any(parent in family[twin] for twin in twins if twin != i):
            break
        whole = by_id.get(parent, whole)
    if whole is None:
        return ""
    own = clean(by_id[i].text_content())
    headings = list(whole.iter("h1", "h2", "h3", "h4", "h5", "h6", "caption", "legend", "th"))
    for part in [*headings, *whole.iter()]:
        words = clean(part.text_content() if part in headings else part.text)
        if len(words) > 2 and words != own:
            return words[:80]
    return ""


def checked(element, tree):
    """Whether a box is ticked, for the box itself or its label. None if it is neither."""
    inputs = [element] if element.tag == "input" else list(element.iter("input"))
    if element.tag == "label" and element.get("for"):
        inputs += tree.xpath("//input[@id=$name]", name=element.get("for"))
    boxes = [i for i in inputs if i.get("type") in ("checkbox", "radio")]
    # The data set marks what is ticked, and says nothing about the rest.
    return any(i.get("input_checked") == "true" for i in boxes) if len(boxes) == 1 else None


def submits(node, role):
    if role == "link":
        return "no"
    if role == "button":
        return "yes" if node.get("type") in ("submit", "image") else "unsure"
    return None


def convert(row):
    """One saved step in the spec's format, or the reason it cannot be used."""
    nodes = read_candidates(row)
    tree = html.fromstring(row["raw_html"])
    by_id = {e.get("backend_node_id"): e for e in tree.iter() if isinstance(e.tag, str)}
    family = {
        i: [a.get("backend_node_id") for a in by_id[i].iterancestors()] for i in nodes if i in by_id
    }

    controls = {i for i, n in nodes.items() if role_of(n) and i in by_id}
    # A bare clickable box counts only if no real control is inside or around it.
    covered = set(controls)
    for i in controls:
        covered.update(family[i])
    for i, node in nodes.items():
        if i in family and i not in covered and node.get("is_clickable") == "true":
            if not covered.intersection(family[i]):
                controls.add(i)
                covered.add(i)

    targets = []
    for raw in row["pos_candidates"]:
        i = json.loads(raw)["backend_node_id"]
        around = [i, *family.get(i, [])]
        inside = [c for c in controls if i in family.get(c, [])]
        hit = next((c for c in around if c in controls), inside[0] if len(inside) == 1 else None)
        if hit:
            targets.append(hit)
    if not targets:
        return None, "the clicked thing is not a control we can list"

    picture = Image.open(io.BytesIO(row["screenshot"]["bytes"])).convert("RGB")
    left, top, width, height = nodes[targets[0]]["box"]
    if top + height > picture.height or left + width > picture.width:
        return None, "the clicked control is outside the picture"

    # Place the screen so the control is on it, at a height that depends only on the step.
    # S311: this picks a scroll position, not a secret.
    choose = random.Random(row["action_uid"])  # noqa: S311
    lowest = max(0, int(top + height) - SCREEN_HEIGHT)
    highest = max(0, min(int(top), picture.height - SCREEN_HEIGHT))
    scroll = choose.randint(min(lowest, highest), max(lowest, highest))

    def order(i):
        y = nodes[i]["box"][1]
        seen = scroll <= y < scroll + SCREEN_HEIGHT
        # The last part keeps the numbering the same on every run when two controls share a corner.
        return (not seen, y, nodes[i]["box"][0], int(i))

    listed = sorted(controls, key=order)[:MAX_ELEMENTS]
    if not set(targets) & set(listed):
        return None, "the page has too many controls to list"

    twins = {}
    for i in listed:
        twins.setdefault((role_of(nodes[i]), name_of(nodes[i], by_id[i])), []).append(i)
    elements, boxes, refs = [], {}, {}
    for number, i in enumerate(listed):
        node, ref = nodes[i], f"e{number}"
        role = role_of(node) or "button"
        item = {"ref": ref, "role": role, "name": name_of(node, by_id[i]), "enabled": True}
        if role in ("textbox", "searchbox", "combobox", "spinbutton"):
            item["filled"] = bool(clean(node.get("input_value")))
        if node.get("type") == "password":
            item["secret"] = True
        if (ticked := checked(by_id[i], tree)) is not None:
            item["checked"] = ticked
        same = twins[role_of(node), name_of(node, by_id[i])]
        if len(same) > 1 and (group := group_of(i, same, by_id, family)):
            item["group"] = group
        sends = submits(node, role)
        if sends:
            item["submits"] = sends
        elements.append(item)
        x, y, w, h = node["box"]
        if scroll <= y < scroll + SCREEN_HEIGHT:
            boxes[ref] = [round(x), round(y - scroll), round(w), round(h)]
        refs[i] = ref

    texts = []
    for i in sorted((i for i in nodes if nodes[i]["tag"] in TEXT_TAGS and i in by_id), key=order):
        inner = controls.intersection(family[i]) or any(i in family[c] for c in controls)
        words = clean(by_id[i].text_content())
        if words and not inner:
            item = {"ref": f"t{len(texts)}", "role": "paragraph", "text": words}
            if re.fullmatch(r"h[1-6]", nodes[i]["tag"]):
                item.update(role="heading", level=int(nodes[i]["tag"][1]))
            texts.append(item)

    if any(SIGNED_IN.search(e["name"]) for e in elements):
        return None, "the page is signed in"
    if any(SIGNED_IN.search(t["text"]) for t in texts):
        return None, "the page is signed in"

    uid, site = row["action_uid"], row["website"]
    title = tree.findtext(".//title")
    screen = picture.crop((0, scroll, picture.width, min(scroll + SCREEN_HEIGHT, picture.height)))
    operation = json.loads(row["operation"])
    observation = {
        "type": "observation", "spec": 2, "id": f"o-{uid[:8]}", "surface": "s-1",
        # The data set names the site and not the address.
        "url": f"https://{site}/" if "." in site else f"https://{site}.example/",
        "title": clean(title), "load": "settled", "barrier": {"kind": "none"},
        "text": texts[:MAX_TEXTS], "elements": elements,
        "complete": {
            "text": len(texts) <= MAX_TEXTS,
            "elements": len(controls) <= MAX_ELEMENTS,
            "frames": False,
        },
        "picture": {"id": f"img-{uid[:8]}", "width": screen.width, "height": screen.height},
        "boxes": boxes,
    }  # fmt: skip
    done = row["action_reprs"][: int(row["target_action_index"])]
    step = {
        "id": uid, "site": site, "task": row["confirmed_task"],
        "history": [write_done(a) for a in done],
        "observation": observation,
        "right": [
            {"action": operation["op"].lower(), "ref": refs[t], **value_of(operation)}
            for t in dict.fromkeys(targets) if t in refs
        ],
    }  # fmt: skip
    return (step, screen), None


def value_of(operation):
    if operation["op"] == "TYPE":
        return {"text": operation["value"]}
    if operation["op"] == "SELECT":
        return {"option": operation["value"]}
    return {}


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("sources", nargs="+", type=Path, help="Multimodal-Mind2Web parquet files")
    parser.add_argument("--out", type=Path, default=CACHE / "pages")
    parser.add_argument("--per-site", type=int, default=6, help="most steps to keep from one site")
    options = parser.parse_args()
    if Path(__file__).resolve().parents[2] in options.out.resolve().parents:
        sys.exit("Saved pages belong to other people. Choose a folder outside this repository.")
    options.out.mkdir(parents=True, exist_ok=True)

    dropped, kept, per_site = Counter(), [], Counter()
    for source in options.sources:
        for batch in parquet.ParquetFile(source).iter_batches(batch_size=16):
            rows = batch.to_pylist()
            # A fixed order that has nothing to do with the page's contents.
            rows.sort(key=lambda r: hashlib.sha256(r["action_uid"].encode()).hexdigest())
            for row in rows:
                if per_site[row["website"]] >= options.per_site:
                    dropped["enough steps from that site"] += 1
                    continue
                if not row["pos_candidates"]:
                    dropped["the data set does not say what was clicked"] += 1
                    continue
                result, reason = convert(row)
                if reason:
                    dropped[reason] += 1
                    continue
                step, screen = result
                per_site[row["website"]] += 1
                screen.save(options.out / f"{step['id']}.jpg", quality=88)
                kept.append(step)
    with (options.out / "steps.jsonl").open("w") as file:
        file.writelines(json.dumps(step) + "\n" for step in kept)
    print(f"{len(kept)} steps from {len(per_site)} sites, in {options.out}")
    for reason, count in dropped.most_common():
        print(f"  left out {count}: {reason}")


if __name__ == "__main__":
    main()
