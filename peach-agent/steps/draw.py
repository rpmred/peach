"""Draw our own pages, so that a model that looks at the screen can be tested on them too."""

import io
import unicodedata

from PIL import Image, ImageDraw, ImageFont

WIDTH, HEIGHT, EDGE = 1280, 720, 48
INK, FAINT, LINE, BLUE = "#1b1b1b", "#9a9a9a", "#8a8a8a", "#0b57d0"
FIELDS = ("textbox", "searchbox", "combobox")


def plain_letters(value):
    """The page with accents taken off its letters, because the built-in font has none."""
    if isinstance(value, str):
        return "".join(c for c in unicodedata.normalize("NFKD", value) if ord(c) < 127)
    if isinstance(value, list):
        return [plain_letters(item) for item in value]
    if isinstance(value, dict):
        return {key: plain_letters(item) for key, item in value.items()}
    return value


def wrap(words, font, width):
    lines = [""]
    for word in words.split():
        longer = f"{lines[-1]} {word}".strip()
        if font.getlength(longer) <= width or not lines[-1]:
            lines[-1] = longer
        else:
            lines.append(word)
    return lines


def draw(page, site):
    """The page as a JPEG, with the size of the picture and the place of every control in it."""
    page = plain_letters(page)
    image = Image.new("RGB", (WIDTH, HEIGHT), "white")
    pen, boxes = ImageDraw.Draw(image), {}
    small, plain, big = (ImageFont.load_default(size) for size in (16, 19, 32))
    pen.text((EDGE, 20), site, INK, plain)
    x, y = EDGE, 62
    for link in (e for e in page["elements"] if e["role"] == "link"):
        width = int(plain.getlength(link["name"])) + 1
        if x + width > WIDTH - EDGE:
            x, y = EDGE, y + 36
        pen.text((x, y), link["name"], BLUE if link["enabled"] else FAINT, plain)
        boxes[link["ref"]] = [x, y, width, 26]
        x += width + 32
    y += 44
    pen.line((0, y, WIDTH, y), "#dddddd")
    y += 18
    for text in page["text"]:
        font, step = (big, 44) if text["role"] == "heading" else (plain, 27)
        for line in wrap(text["text"], font, WIDTH - 2 * EDGE):
            pen.text((EDGE, y), line, INK, font)
            y += step
        y += 6
    for control in (e for e in page["elements"] if e["role"] != "link"):
        name, ink = control["name"], INK if control["enabled"] else FAINT
        if control["role"] in FIELDS:
            pen.text((EDGE, y), name, ink, small)
            box = [EDGE, y + 22, 440, 38]
            pen.rectangle((box[0], box[1], box[0] + box[2], box[1] + box[3]), outline=LINE)
            if control.get("filled"):
                # What a field holds is never sent (section 5 of the spec), so it is blanked here.
                pen.rectangle((box[0] + 10, box[1] + 11, box[0] + 170, box[1] + 27), "#c4c4c4")
            if control["role"] == "combobox":
                right, top = box[0] + box[2] - 26, box[1] + 15
                pen.polygon([(right, top), (right + 12, top), (right + 6, top + 8)], ink)
            y += 72
        elif control["role"] == "checkbox":
            pen.rectangle((EDGE, y + 4, EDGE + 18, y + 22), outline=LINE)
            pen.text((EDGE + 28, y), name, ink, plain)
            box = [EDGE, y, 28 + int(plain.getlength(name)) + 1, 26]
            y += 38
        else:
            box = [EDGE, y, int(plain.getlength(name)) + 33, 40]
            fill = "#eeeeee" if control["enabled"] else "#f7f7f7"
            place = (box[0], box[1], box[0] + box[2], box[1] + box[3])
            pen.rounded_rectangle(place, 6, fill, LINE)
            pen.text((EDGE + 16, y + 8), name, ink, plain)
            y += 52
        boxes[control["ref"]] = box
    if page["load"] == "loading":
        pen.arc((WIDTH // 2 - 24, 420, WIDTH // 2 + 24, 468), 0, 280, LINE, 5)
        y = max(y, 468)
    if not (page["complete"]["text"] and page["complete"]["elements"]):
        # There is more below: something runs off the bottom edge, and the scroll bar is short.
        pen.rectangle((EDGE, y + 16, WIDTH - EDGE, HEIGHT), "#e4e4e4")
        pen.rectangle((WIDTH - 14, 0, WIDTH, HEIGHT), "#f1f1f1")
        pen.rounded_rectangle((WIDTH - 12, 2, WIDTH - 2, 180), 5, "#b0b0b0")
    if y > HEIGHT:
        raise ValueError(f"{page['id']} does not fit in the picture")
    out = io.BytesIO()
    image.save(out, "JPEG", quality=92)
    size = {"id": f"img-{page['id'].removeprefix('o-')}", "width": WIDTH, "height": HEIGHT}
    return out.getvalue(), size, boxes
