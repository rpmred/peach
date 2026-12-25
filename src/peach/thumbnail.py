"""Tiny always-on-top window mirroring what the browser paints while a page loads.

The window runs in its own process because Tk must own a main thread. This file is
executed by path there, so nothing outside the standard library may be imported at
module level.
"""

from __future__ import annotations

import asyncio
import base64
import importlib.util
import struct
import sys

WIDTH, HEIGHT = 320, 180
FRAME_INTERVAL = 0.1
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
            self.shown = int(output or 0)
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


def _stay_in_background():
    """Tk makes a foreground macOS app with a Dock icon; a thumbnail must not take focus."""
    import ctypes

    objc = ctypes.CDLL("/usr/lib/libobjc.dylib")
    objc.objc_getClass.restype = objc.sel_registerName.restype = ctypes.c_void_p

    def send(target, selector, *args):
        types = [ctypes.c_long] * len(args)
        call = ctypes.CFUNCTYPE(ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, *types)(
            ("objc_msgSend", objc)
        )
        return call(target, objc.sel_registerName(selector), *args)

    app = send(objc.objc_getClass(b"NSApplication"), b"sharedApplication")
    send(app, b"setActivationPolicy:", 1)
    send(app, b"deactivate")


def window():
    import pathlib
    import queue
    import threading
    import tkinter

    root = tkinter.Tk(className="peach")
    icon = pathlib.Path(__file__).resolve().with_name("icon.png")
    if icon.is_file():
        try:
            root.iconphoto(True, tkinter.PhotoImage(file=str(icon)))
        except tkinter.TclError:
            pass  # The preview opens without its icon if this Tk cannot show one.
    root.withdraw()
    root.title("peach")
    root.resizable(False, False)
    if root.tk.call("tk", "windowingsystem") == "aqua":
        root.tk.call(
            "::tk::unsupported::MacWindowStyle", "style", root, "floating", "closeBox"
        )
        _stay_in_background()
    else:
        root.attributes("-type", "utility")
    root.attributes("-topmost", True)
    x = root.winfo_screenwidth() - WIDTH - 24
    y = root.winfo_screenheight() - HEIGHT - 96
    root.geometry(f"{WIDTH}x{HEIGHT}+{x}+{y}")
    view = tkinter.Label(root, borderwidth=0, background="white")
    view.pack(fill="both", expand=True)

    frames = queue.Queue()
    shown = 0

    def read():
        stream = sys.stdin.buffer
        while len(header := stream.read(4)) == 4:
            frames.put(stream.read(struct.unpack(">I", header)[0]))
        frames.put(None)

    def paint():
        nonlocal shown
        while not frames.empty():
            data = frames.get()
            if data is None:
                root.destroy()
                return
            view.image = tkinter.PhotoImage(data=data, format="png")
            view.configure(image=view.image)
            root.update_idletasks()
            shown += 1
        root.after(30, paint)

    root.deiconify()
    root.update()
    print("ready", flush=True)
    threading.Thread(target=read, daemon=True).start()
    paint()
    root.mainloop()
    print(shown, flush=True)


if __name__ == "__main__":
    window()
