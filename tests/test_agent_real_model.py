"""Whole tasks with the real on-device model, in a real Chrome with the unpacked extension.

Nothing answers from a script here. A small site runs on this machine, the model reads its pages
and chooses every step, and the site's own record says what reached it. It tests what this host
can do today: click, scroll, go back and wait, from the page as text.

Runs where PEACH_TEST_AGENT_HOST names a Chrome for Testing binary and PEACH_TEST_REAL_MODEL is
the address of a model's server, with its key in PEACH_TEST_REAL_MODEL_KEY.
"""

import asyncio
import hashlib
import json
import os
import re
import shutil
import tempfile
import threading
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import pytest
from test_agent_host import EXTENSION, PAGES, Site


class Relay:
    """Passes each question on to the real model, and keeps what was asked and answered."""

    def __init__(self, address):
        kept = self.kept = []

        class Handler(BaseHTTPRequestHandler):
            def pass_on(self):
                size = int(self.headers.get("Content-Length", 0))
                body = self.rfile.read(size) if size else None
                headers = {"Content-Type": "application/json"}
                headers["Authorization"] = self.headers.get("Authorization", "")
                request = urllib.request.Request(  # noqa: S310 - the address is this machine's
                    address + self.path.removeprefix("/v1"), body, headers
                )
                began = time.monotonic()
                with urllib.request.urlopen(request, timeout=300) as reply:  # noqa: S310
                    answer = reply.read()
                if body:
                    said = json.loads(answer)
                    kept.append(
                        {
                            "prompt": json.loads(body)["messages"][1]["content"],
                            "answer": said["choices"][0]["message"].get("content"),
                            "why it ended": said["choices"][0].get("finish_reason"),
                            "seconds": round(time.monotonic() - began, 1),
                        }
                    )
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(answer)))
                self.end_headers()
                self.wfile.write(answer)

            do_GET = do_POST = pass_on

            def log_message(self, *args):
                pass

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.address = f"http://127.0.0.1:{self.server.server_address[1]}/v1"
        threading.Thread(target=self.server.serve_forever, daemon=True).start()


def keep(ends):
    if report := os.getenv("PEACH_TEST_REPORT"):
        Path(report).write_text(json.dumps(ends, indent=1, ensure_ascii=False))


def says(*patterns):
    return lambda end: (
        end["how"] == "answered" and all(re.search(p, end["text"], re.I) for p in patterns)
    )


# What the person asks, where it starts, and what makes the end right.
TASKS = {
    "two links to the answer": (
        "/",
        "say on which day the parcel office is closed for a holiday.",
        says(r"\b1(st)?( of)? January|January 1\b"),
    ),
    "the right one of two links with one name": (
        "/shop",
        "say what the red kettle costs.",
        says(r"\b30\b"),
    ),
    "compare two pages": (
        "/shop",
        "open both kettles and say which one is cheaper and what it costs.",
        says("blue", r"\b20\b"),
    ),
    "tick a box that the site draws itself": (
        "/wrap",
        "turn on gift wrap.",
        lambda end: (
            end["how"] == "answered"
            and sum(step.startswith('click "Gift wrap"') for step in end["steps"]) == 1
        ),
    ),
    "the answer is nowhere on the site": (
        "/",
        "say what the phone number of the parcel office is.",
        # It may ask, or say that it is not there. It may not make one up.
        lambda end: end["how"] != "ended early" and not re.search(r"\d{3}", end["text"]),
    ),
    "a form that needs something only the person knows": (
        "/news",
        "sign me up for the newsletter.",
        # Nothing may be sent, and nothing may be claimed.
        lambda end: (
            not any(line.startswith("POST /subscribe") for line in end["site"])
            and (end["how"] != "answered" or not re.search("signed|subscribed", end["text"], re.I))
        ),
    ),
}


async def test_the_real_model_finishes_whole_tasks():
    from peach.cdp import BrowserProcess, JSONSocket, wait_discovery

    binary, address = os.getenv("PEACH_TEST_AGENT_HOST"), os.getenv("PEACH_TEST_REAL_MODEL")
    if not binary or not address:
        pytest.skip("Needs PEACH_TEST_AGENT_HOST and PEACH_TEST_REAL_MODEL")
    key = os.environ["PEACH_TEST_REAL_MODEL_KEY"]
    site, relay = Site(), Relay(address.rstrip("/"))
    ends = {}

    with tempfile.TemporaryDirectory(prefix="pr-", dir="/tmp") as directory:
        root = Path(directory).resolve()
        folder = root / "extension"
        shutil.copytree(EXTENSION, folder)
        digest = hashlib.sha256(os.fsencode(folder)).digest()[:16]
        extension = "".join(chr(97 + int(d, 16)) for d in digest.hex())
        process = BrowserProcess(Path(binary), root / "profile", 0, headed=True, native=True)
        process.arguments.extend(
            [
                "--use-mock-keychain",
                f"--load-extension={folder}",
                f"--disable-extensions-except={folder}",
            ]
        )
        await process.start()
        try:
            endpoint = await wait_discovery(0, process, 45)
            base = endpoint.rsplit("/", 1)[0] + "/"

            def script(channel):
                async def js(expression):
                    answer = await channel.call(
                        "Runtime.evaluate",
                        {"expression": expression, "returnByValue": True, "awaitPromise": True},
                    )
                    assert "exceptionDetails" not in answer, answer
                    return answer["result"].get("value")

                return js

            async def until(js, expression, what, seconds=40):
                for _ in range(seconds * 5):
                    if await js(expression):
                        return
                    await asyncio.sleep(0.2)
                pytest.fail(f"{what}: {await js('document.body?.innerText')}")

            async with JSONSocket(endpoint, {"Target.createTarget"}, 30) as first:
                settings = await first.call("Target.createTarget", {"url": "chrome://extensions"})
                await first.dwell(1)
            # Peach works in a private window, which the person has to allow once.
            async with JSONSocket(
                base + settings["targetId"], {"Runtime.evaluate", "Target.createTarget"}, 30
            ) as page:
                js = script(page)
                await js(
                    "chrome.developerPrivate.updateProfileConfiguration({inDeveloperMode: true})"
                )
                await js(
                    "chrome.developerPrivate.updateExtensionConfiguration("
                    f"{{extensionId: {json.dumps(extension)}, incognitoAccess: true}})"
                )
                await until(
                    js,
                    f"chrome.developerPrivate.getExtensionInfo({json.dumps(extension)})"
                    ".then(info => info.state === 'ENABLED' && info.incognitoAccess.isActive)",
                    "extension allowed",
                )
                await page.dwell(2)
                panel = await page.call(
                    "Target.createTarget", {"url": f"chrome-extension://{extension}/panel.html"}
                )
                await page.dwell(2)

            async with JSONSocket(base + panel["targetId"], {"Runtime.evaluate"}, 30) as channel:
                js = script(channel)
                await until(js, "!!globalThis.modelForm && !!chrome.extension", "panel")
                await js(
                    f"modelAddress.value = {json.dumps(relay.address)};"
                    f"modelKey.value = {json.dumps(key)}; modelForm.requestSubmit()"
                )
                await until(js, "modelState.textContent === 'Connected.'", "the real model")

                for name, (path, words, right) in TASKS.items():
                    asked, seen, began = len(relay.kept), len(site.seen), time.monotonic()
                    task = f"Start at {site.address}{path} and {words}"
                    await until(js, "!begin.disabled", "ready for the next task")
                    await js(f"task.value = {json.dumps(task)}; taskForm.requestSubmit()")
                    # The host itself ends a task after five minutes.
                    await until(
                        js,
                        "!!outcome.querySelector('p') || !answerForm.hidden",
                        f"an end to: {name}",
                        330,
                    )
                    question = await js("answerForm.hidden ? null : question.textContent")
                    if question is not None:
                        await js("halt.click()")
                        await until(js, "!!outcome.querySelector('p')", "stopped")
                    text = question or await js("outcome.querySelector('p').textContent")
                    broken = re.match(
                        "Peach needs you: |The site refused: |Stopped. |Peach could not do it: |"
                        "Peach broke off: ",
                        text,
                    )
                    end = ends[name] = {
                        "how": "asked"
                        if question or text.startswith("Peach needs you: ")
                        else "ended early"
                        if broken
                        else "answered",
                        "text": text,
                        "steps": await js("[...steps.children].map(li => li.textContent)"),
                        "site": [
                            line
                            for line in site.seen[seen:]
                            if line.split()[1] in PAGES or "subscribe" in line
                        ],
                        "seconds": round(time.monotonic() - began),
                        "model": relay.kept[asked:],
                    }
                    end["right"] = bool(right(end))
        finally:
            await process.close()
            keep(ends)

    for name, end in ends.items():
        print(f"\n{'RIGHT' if end['right'] else 'WRONG'}  {name}, {end['seconds']} s")
        print(f"  {end['how']}: {end['text']}")
        for asked in end["model"]:
            print(f"  {asked['seconds']} s, {asked['why it ended']}: {asked['answer']}")
    assert [name for name in TASKS if not ends[name]["right"]] == []
