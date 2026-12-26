"""Tiny always-on-top overlay mirroring what the browser paints while a page loads.

It has no title bar or border from the desktop. Its own frame takes its colours from
icon.png and carries three buttons: close, collapse to the strip, and pause the picture.

The window runs in its own process because Tk must own a main thread. This file is
executed by path there, so nothing outside the standard library may be imported at
module level.
"""

from __future__ import annotations

import asyncio
import base64
import importlib.util
import math
import os
import struct
import sys

WIDTH, HEIGHT = 320, 180
FRAME_INTERVAL = 0.1
# The overlay's colours, taken from icon.png: its night sky, outline and neon.
NIGHT, DUSK, OUTLINE = "#0d0629", "#250b51", "#080017"
CYAN, PINK, YELLOW, BLUE = "#50d8f0", "#f85078", "#e8c050", "#3058f8"
# Height of the strip that holds the buttons, their radius, and their spacing.
BAR, BUTTON, SPACING = 24, 8, 22
METHODS = frozenset({"Page.startScreencast", "Page.screencastFrameAck"})


class Thumbnail:
    """Parent side: relays Page.screencastFrame events to the window process."""

    def __init__(self):
        self.process = None
        self.pump = None
        self.events = asyncio.Queue()
        self.shown = 0

    async def __aenter__(self):
        from .errors import EngineUnavailable

        if importlib.util.find_spec("_tkinter") is None:
            raise EngineUnavailable("--thumbnail needs a Python built with tkinter")
        self.process = await asyncio.create_subprocess_exec(
            sys.executable,
            "-I",
            __file__,
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        try:
            async with asyncio.timeout(20):
                ready = await self.process.stdout.readline()
        except TimeoutError:
            ready = b""
        if ready != b"ready\n":
            if self.process.returncode is None:
                self.process.kill()
            _, detail = await self.process.communicate()
            reason = (detail.decode(errors="replace").strip().splitlines() or ["no response"])[-1]
            raise EngineUnavailable(f"Could not open the thumbnail window: {reason[:300]}")
        return self

    async def __aexit__(self, error_type, error, traceback):
        await self.detach()
        try:
            async with asyncio.timeout(5):
                output, _ = await self.process.communicate()
            try:
                self.shown = int(output or 0)
            except ValueError:
                self.shown = None  # Not known, so not reported, and no reason to fail.
        except TimeoutError:
            self.process.kill()
            await self.process.wait()

    async def attach(self, socket):
        await self.detach()
        self.events = asyncio.Queue()
        await socket.call(
            "Page.startScreencast", {"format": "png", "maxWidth": WIDTH, "maxHeight": HEIGHT}
        )
        self.pump = asyncio.create_task(self._relay(socket))

    async def detach(self):
        if self.pump:
            self.pump.cancel()
            await asyncio.gather(self.pump, return_exceptions=True)
            self.pump = None

    async def _relay(self, socket):
        while True:
            event = await self.events.get()
            image = base64.b64decode(event["data"])
            try:
                self.process.stdin.write(struct.pack(">I", len(image)) + image)
                await self.process.stdin.drain()
            except (BrokenPipeError, ConnectionResetError):
                return  # The user closed the window; the capture itself carries on.
            # Chrome sends the next frame only once this one is acknowledged.
            await asyncio.sleep(FRAME_INTERVAL)
            await socket.call("Page.screencastFrameAck", {"sessionId": event["sessionId"]})


def _cocoa():
    """libobjc and a way to send it messages; arguments are given as ctypes values."""
    import ctypes

    objc = ctypes.CDLL("/usr/lib/libobjc.dylib")
    objc.objc_getClass.restype = objc.sel_registerName.restype = ctypes.c_void_p

    def send(target, selector, *args, returns=ctypes.c_void_p):
        kinds = [ctypes.c_void_p, ctypes.c_void_p, *map(type, args)]
        call = ctypes.CFUNCTYPE(returns, *kinds)(("objc_msgSend", objc))
        return call(target, objc.sel_registerName(selector), *args)

    return ctypes, objc, send


def _stay_in_background():
    """Tk makes a foreground macOS app with a Dock icon; a thumbnail must not take focus."""
    ctypes, objc, send = _cocoa()
    app = send(objc.objc_getClass(b"NSApplication"), b"sharedApplication")
    send(app, b"setActivationPolicy:", ctypes.c_long(1))
    send(app, b"deactivate")


def _round_corners(radius):
    """Cut this process's windows to rounded corners that the desktop shows through.

    A Tk canvas cannot paint transparency, so the corners are taken off the layer that
    backs the window instead, and the window's shadow is redrawn to the new outline.
    """
    ctypes, objc, send = _cocoa()
    app = send(objc.objc_getClass(b"NSApplication"), b"sharedApplication")
    clear = send(objc.objc_getClass(b"NSColor"), b"clearColor")
    windows = send(app, b"windows")
    for index in range(send(windows, b"count", returns=ctypes.c_ulong)):
        window = send(windows, b"objectAtIndex:", ctypes.c_ulong(index))
        layer = send(send(window, b"contentView"), b"layer")
        if layer:
            send(layer, b"setCornerRadius:", ctypes.c_double(radius), returns=None)
            send(layer, b"setMasksToBounds:", ctypes.c_bool(True), returns=None)
            send(window, b"setBackgroundColor:", ctypes.c_void_p(clear), returns=None)
            send(window, b"invalidateShadow", returns=None)


class Overlay:
    """What the window shows: the page inside a neon frame, and three buttons.

    Each desktop gets its own shape. Aqua has rounded, transparent corners and its
    buttons on the left with close first, where a Mac keeps them. X11 cannot shape a
    window, so there the frame is square, with the buttons on the right and close last.
    """

    def __init__(self, tkinter, root, system):
        self.tkinter, self.root = tkinter, root
        self.aqua = system == "aqua"
        self.radius = 11 if self.aqua else 0
        self.edge = 7 if self.aqua else 5
        self.width = WIDTH + 2 * self.edge
        self.paused = self.collapsed = False
        # Height of the page area. It follows the frames, which are as wide as the area
        # but only as tall as the browser's own viewport makes them.
        self.tall = HEIGHT
        self.hover = self.armed = self.grab = None
        self.image = self.pending = None
        self.shown = 0
        centre = self.edge + BAR // 2
        if self.aqua:
            names, first = ("close", "collapse", "pause"), self.edge + 6 + BUTTON
        else:
            names = ("pause", "collapse", "close")
            first = self.width - self.edge - 6 - BUTTON - 2 * SPACING
        self.buttons = {name: (first + SPACING * place, centre) for place, name in enumerate(names)}
        self.canvas = tkinter.Canvas(
            root,
            width=self.width,
            height=self.height,
            highlightthickness=0,
            borderwidth=0,
            background=OUTLINE,
        )
        self.canvas.pack()
        self.canvas.bind("<Motion>", self._move)
        self.canvas.bind("<Leave>", lambda event: self._point(None))
        self.canvas.bind("<ButtonPress-1>", self._press)
        self.canvas.bind("<B1-Motion>", self._drag)
        self.canvas.bind("<ButtonRelease-1>", self._release)
        self.draw()

    @property
    def height(self):
        return 2 * self.edge + BAR + (0 if self.collapsed else self.tall)

    def frame(self, data):
        """A new picture of the page. Held back while paused or collapsed."""
        if self.paused or self.collapsed:
            self.pending = data
            return
        self.pending = None
        self.image = self.tkinter.PhotoImage(data=data, format="png")
        if self.image.height() != self.tall and 0 < self.image.height() <= HEIGHT:
            self.tall = self.image.height()
            self._resize()
            self.draw()
        self.canvas.itemconfigure("picture", image=self.image)
        self.root.update_idletasks()
        self.shown += 1

    def press(self, name):
        if name == "close":
            self.root.destroy()
            return
        if name == "pause":
            self.paused = not self.paused
        else:
            self.collapsed = not self.collapsed
            self._resize()
        self.draw()
        if self.pending is not None:
            self.frame(self.pending)

    def _resize(self):
        x, y = self.root.winfo_x(), self.root.winfo_y()
        self.root.geometry(f"{self.width}x{self.height}+{x}+{y}")

    def draw(self):
        canvas, width, height, edge = self.canvas, self.width, self.height, self.edge
        canvas.delete("all")
        canvas.configure(height=height)
        # The icon's sticker edge: the dark outline behind, a cyan rim, then the night sky.
        self._plate(2, CYAN)
        self._plate(4, NIGHT)
        bottom = height - 4 if self.collapsed else edge + BAR
        for row in range(4, bottom):
            indent = self._indent(row, 4, height - 4, max(self.radius - 4, 0))
            canvas.create_line(
                4 + indent, row, width - 4 - indent, row, fill=_blend(DUSK, NIGHT, (row - 4) / BAR)
            )
        centre = edge + BAR // 2
        places = [x for x, _ in self.buttons.values()]
        if self.aqua:
            grip = (max(places) + BUTTON + 10, width - edge - 8)
        else:
            grip = (edge + 8, min(places) - BUTTON - 10)
        # The dash-dot line of the icon's ring, as the place to drag the window by.
        canvas.create_line(grip[0], centre, grip[1], centre, fill=BLUE, width=2, dash=(10, 4, 2, 4))
        if not self.collapsed:
            top = edge + BAR
            area = (edge, top, edge + WIDTH, top + self.tall)
            canvas.create_rectangle(*area, fill=OUTLINE, outline="")
            canvas.create_image(
                edge + WIDTH // 2, top + self.tall // 2, image=self.image or "", tags="picture"
            )
        for name in self.buttons:
            self._button(name)

    def _plate(self, inset, colour):
        canvas = self.canvas
        left, top, right, bottom = inset, inset, self.width - inset, self.height - inset
        radius = max(self.radius - inset, 0)
        if not radius:
            canvas.create_rectangle(left, top, right, bottom, fill=colour, outline="")
            return
        canvas.create_rectangle(left + radius, top, right - radius, bottom, fill=colour, outline="")
        canvas.create_rectangle(left, top + radius, right, bottom - radius, fill=colour, outline="")
        across = 2 * radius
        for x in (left, right - across):
            for y in (top, bottom - across):
                canvas.create_oval(x, y, x + across, y + across, fill=colour, outline="")

    @staticmethod
    def _indent(row, top, bottom, radius):
        """How far in from the side a row of the panel starts, given its round corners."""
        depth = min(row + 0.5 - top, bottom - row - 0.5)
        if depth >= radius:
            return 0
        return math.ceil(radius - math.sqrt(radius**2 - (radius - depth) ** 2))

    def _button(self, name):
        canvas, (x, y) = self.canvas, self.buttons[name]
        canvas.delete(name)
        neon = {"close": PINK, "collapse": YELLOW, "pause": CYAN}[name]
        lit = self.hover == name
        fill, ink = (neon, OUTLINE) if lit else (OUTLINE, neon)
        box = (x - BUTTON, y - BUTTON, x + BUTTON, y + BUTTON)
        canvas.create_oval(*box, fill=fill, outline=neon, width=2, tags=name)
        stroke = {"fill": ink, "width": 2, "capstyle": "round", "tags": name}
        if name == "close":
            canvas.create_line(x - 3, y - 3, x + 3, y + 3, **stroke)
            canvas.create_line(x - 3, y + 3, x + 3, y - 3, **stroke)
        elif name == "collapse" and self.collapsed:
            canvas.create_rectangle(x - 4, y - 3, x + 4, y + 3, outline=ink, width=2, tags=name)
        elif name == "collapse":
            canvas.create_line(x - 4, y, x + 4, y, **stroke)
        elif self.paused:
            arrow = (x - 2, y - 4, x + 4, y, x - 2, y + 4)
            canvas.create_polygon(*arrow, fill=ink, outline="", tags=name)
        else:
            canvas.create_line(x - 2, y - 3, x - 2, y + 3, **stroke)
            canvas.create_line(x + 3, y - 3, x + 3, y + 3, **stroke)

    def _over(self, event):
        for name, (x, y) in self.buttons.items():
            if (event.x - x) ** 2 + (event.y - y) ** 2 <= (BUTTON + 2) ** 2:
                return name
        return None

    def _point(self, name):
        if name == self.hover:
            return
        previous, self.hover = self.hover, name
        for changed in (previous, name):
            if changed:
                self._button(changed)
        hand = "pointinghand" if self.aqua else "hand2"
        self.canvas.configure(cursor=hand if name else "")

    def _move(self, event):
        self._point(self._over(event))

    def _press(self, event):
        self.armed = self._over(event)
        self._point(self.armed)
        if not self.armed:
            self.grab = (event.x_root - self.root.winfo_x(), event.y_root - self.root.winfo_y())

    def _drag(self, event):
        if self.grab:
            self.root.geometry(f"+{event.x_root - self.grab[0]}+{event.y_root - self.grab[1]}")

    def _release(self, event):
        armed, self.armed, self.grab = self.armed, None, None
        # Unlit until the pointer next moves: a window that cannot take the keyboard is
        # not told about movement on macOS, so nothing else would put the light out.
        self._point(None)
        # As with any button, letting go somewhere else calls it off.
        if armed and armed == self._over(event) and self.root.winfo_exists():
            self.press(armed)


def _blend(first, second, share):
    share = min(max(share, 0), 1)
    mixed = (
        round(int(first[at : at + 2], 16) * (1 - share) + int(second[at : at + 2], 16) * share)
        for at in (1, 3, 5)
    )
    return "#{:02x}{:02x}{:02x}".format(*mixed)


def open_window():
    """The overlay with no title bar or border from the desktop, placed bottom right."""
    import pathlib
    import tkinter

    root = tkinter.Tk(className="peach")
    # Withdrawn first: a window that has been shown keeps the title bar it was given.
    root.withdraw()
    icon = pathlib.Path(__file__).resolve().with_name("icon.png")
    if icon.is_file():
        try:
            root.iconphoto(True, tkinter.PhotoImage(file=str(icon)))
        except tkinter.TclError:
            pass  # The preview opens without its icon if this Tk cannot show one.
    root.title("peach")
    root.resizable(False, False)
    system = root.tk.call("tk", "windowingsystem")
    root.overrideredirect(True)
    if system == "aqua":
        root.attributes("-transparent", True)
        root.configure(background="systemTransparent")
        _stay_in_background()
    else:
        root.configure(background=OUTLINE)
    overlay = Overlay(tkinter, root, system)
    x = root.winfo_screenwidth() - overlay.width - 24
    y = root.winfo_screenheight() - overlay.height - 96
    root.geometry(f"{overlay.width}x{overlay.height}+{x}+{y}")
    root.deiconify()
    root.update()
    # Asked for any earlier, "topmost" is forgotten when the window is first shown.
    root.attributes("-topmost", True)
    if system == "aqua":
        try:
            _round_corners(overlay.radius)
        except (OSError, AttributeError, TypeError):
            pass  # Square corners in the outline colour, if this macOS will not round them.
    else:
        # No window manager looks after an undecorated X11 window, so nothing keeps it
        # on top once another window is raised: raise it again every second.
        def keep_above():
            root.lift()
            root.after(1000, keep_above)

        keep_above()
    root.update()
    return root, overlay


def window():
    import queue
    import threading

    root, overlay = open_window()
    frames = queue.Queue()

    def exactly(count):
        # From the descriptor, not sys.stdin: a thread waiting inside that buffer holds
        # its lock, and Python aborts on exit when it cannot take the lock back.
        data = b""
        while len(data) < count and (more := os.read(0, count - len(data))):
            data += more
        return data if len(data) == count else None

    def read():
        while (header := exactly(4)) is not None:
            data = exactly(struct.unpack(">I", header)[0])
            if data is None:
                break
            frames.put(data)
        frames.put(None)

    def paint():
        while not frames.empty():
            data = frames.get()
            if data is None:
                root.destroy()
                return
            overlay.frame(data)
        root.after(30, paint)

    print("ready", flush=True)
    threading.Thread(target=read, daemon=True).start()
    paint()
    root.mainloop()
    print(overlay.shown, flush=True)


if __name__ == "__main__":
    window()
