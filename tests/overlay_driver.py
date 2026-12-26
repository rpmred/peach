"""Open the real overlay, work each of its controls with pointer events, and print what happened.

Run in a process of its own, because Tk has to own a main thread. Tk events are used
because sending real ones needs a permission that a test run does not have.
"""

import json
import struct
import sys
import time
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parents[1] / "src"))

from peach import thumbnail  # noqa: E402


def png(red, green, blue, height=thumbnail.HEIGHT):
    def chunk(kind, data):
        check = struct.pack(">I", zlib.crc32(kind + data))
        return struct.pack(">I", len(data)) + kind + data + check

    row = b"\x00" + bytes((red, green, blue)) * thumbnail.WIDTH
    header = struct.pack(">IIBBBBB", thumbnail.WIDTH, height, 8, 2, 0, 0, 0)
    body = zlib.compress(row * height)
    chunks = chunk(b"IHDR", header) + chunk(b"IDAT", body) + chunk(b"IEND", b"")
    return b"\x89PNG\r\n\x1a\n" + chunks


def main():
    root, overlay = thumbnail.open_window()
    canvas = overlay.canvas
    seen = {
        "system": root.tk.call("tk", "windowingsystem"),
        "undecorated": bool(root.overrideredirect()),
        "topmost": bool(root.attributes("-topmost")),
        "buttons": overlay.buttons,
        "width": overlay.width,
    }

    def pointer(kind, x, y):
        at = {"rootx": root.winfo_rootx() + x, "rooty": root.winfo_rooty() + y}
        canvas.event_generate(kind, x=x, y=y, **at)

    def click(name):
        for kind in ("<Motion>", "<ButtonPress-1>", "<ButtonRelease-1>"):
            pointer(kind, *overlay.buttons[name])
        if name != "close":
            root.update()

    def picture():
        return canvas.itemcget("picture", "image") if canvas.find_withtag("picture") else None

    overlay.frame(png(255, 0, 0))
    root.update()
    seen["first_frame"] = {"shown": overlay.shown, "pictured": bool(picture())}

    pointer("<Motion>", *overlay.buttons["pause"])
    seen["hover"] = {"over": overlay.hover, "cursor": canvas.cget("cursor")}
    pointer("<Motion>", overlay.width // 2, overlay.height - 20)
    seen["hover_off"] = {"over": overlay.hover, "cursor": canvas.cget("cursor")}

    click("pause")
    before = picture()
    overlay.frame(png(0, 255, 0))
    held = picture() == before
    seen["paused"] = {"paused": overlay.paused, "shown": overlay.shown, "held": held}
    click("pause")
    changed = picture() != before
    seen["resumed"] = {"paused": overlay.paused, "shown": overlay.shown, "changed": changed}

    seen["open_height"] = root.winfo_height()
    click("collapse")
    overlay.frame(png(0, 0, 255))
    seen["collapsed"] = {
        "collapsed": overlay.collapsed,
        "height": root.winfo_height(),
        "shown": overlay.shown,
        "pictured": bool(picture()),
    }
    click("collapse")
    seen["expanded"] = {
        "collapsed": overlay.collapsed,
        "height": root.winfo_height(),
        "shown": overlay.shown,
        "pictured": bool(picture()),
    }

    x, y = overlay.buttons["pause"]
    pointer("<ButtonPress-1>", x, y)
    pointer("<ButtonRelease-1>", overlay.width // 2, overlay.height - 20)
    root.update()
    seen["released_elsewhere"] = {"paused": overlay.paused}

    start = (root.winfo_x(), root.winfo_y())
    grip = (overlay.width // 2, overlay.edge + thumbnail.BAR // 2)
    pointer("<ButtonPress-1>", *grip)
    canvas.event_generate(
        "<B1-Motion>",
        x=grip[0] - 60,
        y=grip[1] - 40,
        rootx=root.winfo_rootx() + grip[0] - 60,
        rooty=root.winfo_rooty() + grip[1] - 40,
    )
    root.update()
    pointer("<ButtonRelease-1>", *grip)
    root.update()
    seen["dragged"] = {"from": start, "to": (root.winfo_x(), root.winfo_y())}

    # The browser's frames are shorter than the page area when its viewport is.
    overlay.frame(png(255, 255, 255, height=thumbnail.HEIGHT - 14))
    root.update()
    seen["fitted_height"] = root.winfo_height()

    if seen["system"] != "aqua":
        # Nothing keeps an undecorated X11 window on top, so it has to do that itself:
        # cover it, and see whether it comes back out from underneath.
        states = []
        root.bind("<Visibility>", lambda event: states.append(str(event.state)))
        cover = overlay.tkinter.Toplevel(root)
        cover.overrideredirect(True)
        cover.geometry(f"{overlay.width}x{overlay.height}+{root.winfo_x()}+{root.winfo_y()}")
        waited = time.monotonic() + 3
        while time.monotonic() < waited and states[-1:] != ["VisibilityUnobscured"]:
            root.update()
            time.sleep(0.05)
        seen["covered_then_back_on_top"] = states[:1] != states[-1:] == ["VisibilityUnobscured"]
        cover.destroy()
        root.update()

    click("close")
    try:
        seen["closed"] = not root.winfo_exists()
    except Exception:  # noqa: BLE001 - a destroyed root answers with a TclError
        seen["closed"] = True
    seen["shown_at_close"] = overlay.shown
    print(json.dumps(seen))


main()
