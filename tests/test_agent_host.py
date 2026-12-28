"""Step 2 of the spec: the desktop host, in a real Chrome with the unpacked extension.

A small site and a stand-in for the on-device model run on this machine. The stand-in answers
in the fixed format from what the prompt shows, so the agent, the host and the browser are the
real ones. Runs where PEACH_TEST_AGENT_HOST names a Chrome for Testing binary.
"""

import asyncio
import hashlib
import json
import os
import re
import shutil
import tempfile
import threading
import warnings
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import pytest

EXTENSION = Path(__file__).resolve().parents[1] / "src" / "peach" / "extension"

REPORT = (
    "<script>addEventListener('click', e => navigator.sendBeacon("
    "'/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);"
    # What a page can measure of Chrome's debugging bar: its own height, at load and at each change.
    "navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);"
    "addEventListener('resize', () => navigator.sendBeacon("
    "'/height?at=resize&is=' + innerHeight + '&on=' + location.pathname))</script>"
)
PAGES = {
    "/": "<title>Parcel office</title><h1>Parcel office</h1><p>We keep your parcels safe.</p>"
    "<a href='/hours'>Opening hours</a> <a href='/news'>Newsletter</a>",
    "/hours": "<title>Opening hours</title><h1>Opening hours</h1><p>Weekdays 9 to 5.</p>"
    "<a href='/holiday'>Holiday hours</a>",
    "/holiday": "<title>Holiday hours</title><h1>Holiday hours</h1><p>Closed on 1 January.</p>",
    "/shop": "<title>Shop</title><h1>Kettles</h1><label><input type='checkbox' checked> In stock</label>"
    "<article><h2>Blue kettle</h2><a href='/blue'>Details</a></article>"
    "<article><h2>Red kettle</h2><a href='/red'>Details</a></article>"
    # A link that lies under something else, as a control behind an open dialog does.
    "<div style='position:relative'><a href='/blue'>Hidden offer</a>"
    "<div style='position:absolute;inset:0;background:white'>Sold out</div></div>",
    # A tick box the site hides and draws itself, and a link that wraps over two lines.
    "/wrap": "<title>Options</title><h1>Options</h1>"
    "<input type='checkbox' id='gift' style='position:absolute;opacity:0' "
    "onchange=\"said.textContent = this.checked ? 'Gift wrap is on.' : ''\">"
    "<label for='gift'>Gift wrap</label><p id='said'></p>"
    "<p>aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa <a href='/red'>Red<br>kettle page</a> "
    "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz</p>",
    "/red": "<title>Red kettle</title><h1>Red kettle</h1><p>The red kettle costs 30.</p>",
    "/blue": "<title>Blue kettle</title><h1>Blue kettle</h1><p>The blue kettle costs 20.</p>",
    # Fields in no form, so nothing here sends anything. Each tells the site what real input reached it.
    "/desk": "<title>Order desk</title><h1>Order desk</h1>"
    "<label>Your name <input id='who'></label> <label>City <input id='city' value='Leeds'></label> "
    # A field that rewrites what is typed: it keeps no digits.
    "<label>Code <input id='code' oninput=\"this.value = this.value.replace(/[0-9]/g, '')\"></label> "
    "<label>Size <select id='size'><option>Small<option>Medium<option>Large</select></label> "
    "<label>Card number <input id='card' autocomplete='cc-number'></label> "
    "<label>Find <input id='seek'></label> <button type='button' id='tip'>Delivery</button>"
    "<p id='said'></p><script>"
    "const tell = (what, e, is) => navigator.sendBeacon('/' + what + '?in=' + e.target.id + "
    "'&is=' + encodeURIComponent(is) + '&trusted=' + e.isTrusted);"
    "addEventListener('input', e => e.target.id !== 'size' && tell('typed', e, e.target.value), true);"
    "addEventListener('change', e => e.target.id === 'size' && tell('chose', e, e.target.value), true);"
    "addEventListener('keydown', e => e.key.length > 1 && tell('key', e, e.key), true);"
    "tip.addEventListener('mouseenter', e => { said.textContent = 'Free delivery over 20.'; tell('hover', e, '') });"
    "seek.addEventListener('keydown', e => { if (e.key === 'Enter') said.textContent = 'Looking for ' + seek.value });"
    "</script>",
    "/account": "<title>Account</title><h1>Account</h1><label>Nickname <input id='nick'></label> "
    "<button type='button' onclick=\"navigator.sendBeacon('/closed')\">Close my account</button>"
    "<script>addEventListener('input', e => navigator.sendBeacon('/typed?in=' + e.target.id + "
    "'&is=' + encodeURIComponent(e.target.value)), true)</script>",
    "/news": "<title>Newsletter</title><h1>Newsletter</h1><form method='post' action='/subscribe'>"
    "<label>Email <input name='email' type='email'></label><button>Subscribe</button></form>",
}


class Site:
    """A few linked pages, and a record of every request and click that reached them."""

    def __init__(self):
        seen = self.seen = []

        class Handler(BaseHTTPRequestHandler):
            def reply(self):
                seen.append(f"{self.command} {self.path}")
                body = PAGES.get(self.path)
                self.send_response(200 if body else 204)
                if body:
                    page = ("<!doctype html><meta charset=utf-8>" + body + REPORT).encode()
                    self.send_header("Content-Type", "text/html; charset=utf-8")
                    self.send_header("Content-Length", str(len(page)))
                    self.end_headers()
                    self.wfile.write(page)
                else:
                    self.end_headers()

            do_GET = do_POST = reply

            def log_message(self, *args):
                pass

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.address = f"http://127.0.0.1:{self.server.server_address[1]}"
        threading.Thread(target=self.server.serve_forever, daemon=True).start()


class Model:
    """Stands in for the on-device model: an OpenAI-style server that answers from a script."""

    def __init__(self):
        self.script = lambda prompt: '{"action": "finish", "text": "No script"}'
        self.asked = []
        # Every answer is judged in a call of its own. This judge says yes unless a test says otherwise.
        self.judge = lambda prompt: '{"key_points": [], "success": true, "failure_reason": null}'
        self.judged = []
        self.key = "a-key-for-this-test"
        self.hold = threading.Event()
        self.hold.set()
        model = self

        class Handler(BaseHTTPRequestHandler):
            def send(self, value):
                body = json.dumps(value).encode()
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def refused(self):
                if self.headers.get("Authorization") == "Bearer " + model.key:
                    return False
                self.rfile.read(int(self.headers.get("Content-Length", 0)))
                self.send_response(401)
                self.send_header("Content-Length", "0")
                self.end_headers()
                return True

            def do_GET(self):
                if not self.refused():
                    self.send({"data": [{"id": "first"}, {"id": "second"}]})

            def do_POST(self):
                if self.refused():
                    return
                asked = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
                rules, prompt = (each["content"] for each in asked["messages"][:2])
                if rules.startswith("You judge one run of a browser agent."):
                    model.judged.append(prompt)
                    text = model.judge(prompt)
                else:
                    model.asked.append(asked)
                    model.hold.wait(60)
                    text = model.script(prompt)
                self.send({"choices": [{"message": {"role": "assistant", "content": text}}]})

            def log_message(self, *args):
                pass

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.address = f"http://127.0.0.1:{self.server.server_address[1]}/v1"
        threading.Thread(target=self.server.serve_forever, daemon=True).start()


def click(prompt, kind, name, group=None):
    """The answer that clicks the control with this name, read from the prompt as a model would."""
    belongs = f' in "{re.escape(group)}"' if group else ""
    found = re.search(rf'^(e\d+) {kind} "{re.escape(name)}"{belongs}', prompt, re.M)
    assert found, prompt
    return json.dumps({"action": "click", "ref": found[1], "expect": "the next page"})


def step(prompt, kind, name, **fields):
    """An answer that acts on the control with this name, read from the prompt as a model would."""
    found = re.search(rf'^(e\d+) {kind} "{re.escape(name)}"', prompt, re.M)
    assert found, prompt
    return json.dumps({"ref": found[1], **fields})


def ref(prompt, kind, name):
    found = re.search(rf'^(e\d+) {kind} "{re.escape(name)}"', prompt, re.M)
    assert found, prompt
    return found[1]


def in_turn(*answers):
    """A model that gives these answers one after another, and keeps the prompts it was shown."""
    left, shown = list(answers), []

    def script(prompt):
        shown.append(prompt)
        return left.pop(0)(prompt)

    script.shown = shown
    return script


def finish(text):
    return json.dumps({"action": "finish", "text": text})


def to_the_answer(prompt):
    if "Page: Parcel office" in prompt:
        return click(prompt, "link", "Opening hours")
    if "Page: Opening hours" in prompt:
        return click(prompt, "link", "Holiday hours")
    assert "Closed on 1 January." in prompt, prompt
    return finish("It is closed on 1 January.")


async def test_the_person_asks_and_peach_reads_and_clicks_to_the_answer():
    from peach.cdp import BrowserProcess, JSONSocket, wait_discovery

    if not (binary := os.getenv("PEACH_TEST_AGENT_HOST")):
        pytest.skip("Needs a Chrome for Testing binary in PEACH_TEST_AGENT_HOST")
    site, model = Site(), Model()
    # Chrome does not start with a long profile path.
    with tempfile.TemporaryDirectory(prefix="pa-", dir="/tmp") as directory:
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
            async with JSONSocket(endpoint, {"Target.createTarget"}, 30) as first:
                settings = await first.call("Target.createTarget", {"url": "chrome://extensions"})
                panel = await first.call(
                    "Target.createTarget", {"url": f"chrome-extension://{extension}/panel.html"}
                )
                await first.dwell(1)

            def script(channel):
                async def js(expression):
                    answer = await channel.call(
                        "Runtime.evaluate",
                        {"expression": expression, "returnByValue": True, "awaitPromise": True},
                    )
                    assert "exceptionDetails" not in answer, answer
                    return answer["result"].get("value")

                return js

            def outcome(part):
                return f"outcome.innerText.includes({json.dumps(part)})"

            steps = "[...steps.children].map(li => li.textContent)"
            attached = (
                "chrome.debugger.getTargets().then(all => all.filter(t => t.attached && "
                "t.type === 'page' && t.url.startsWith('http')).length)"
            )

            notes = []

            def helpers(js):
                async def until(expression, what):
                    for _ in range(400):
                        if await js(expression):
                            return
                        await asyncio.sleep(0.1)
                    pytest.fail(
                        f"{what}: "
                        + str(await js("[location.href, document.title, document.body?.innerText]"))
                        + " ".join(notes)
                    )

                async def ask(task):
                    await js(f"task.value = {json.dumps(task)}; taskForm.requestSubmit()")

                return until, ask

            async with JSONSocket(base + panel["targetId"], {"Runtime.evaluate"}, 30) as channel:
                js = script(channel)
                until, ask = helpers(js)

                # No model yet: nothing can start.
                await until("begin.disabled && halt.disabled && answerForm.hidden", "idle panel")
                await js("modelAddress.value = 'http://127.0.0.1:9/v1'; modelForm.requestSubmit()")
                await until(
                    "modelState.textContent.startsWith('No model answered at')", "dead model"
                )
                assert await js("begin.disabled")

                # The model asks for a key. Without the right one it refuses, and the panel says so.
                await js(
                    f"modelAddress.value = {json.dumps(model.address)}; modelForm.requestSubmit()"
                )
                await until("modelState.textContent.endsWith('HTTP 401')", "no key")
                assert await js("begin.disabled")

                # Connect to the model and choose the second one it offers. The choice is saved.
                await js(f"modelKey.value = {json.dumps(model.key)}; modelForm.requestSubmit()")
                await until("modelState.textContent === 'Connected.' && !begin.disabled", "model")
                assert await js("[...modelName.options].map(o => o.value)") == ["first", "second"]
                await js("modelName.value = 'second'; modelName.dispatchEvent(new Event('change'))")
                await until(
                    "chrome.storage.local.get('model').then(s => s.model.name === 'second')",
                    "saved",
                )

                # A private window is not allowed yet, so Peach says how to allow it and starts nothing.
                await ask(f"Start at {site.address}/ and say when the parcel office is closed.")
                await until(outcome("Allow in Incognito"), "private window needed")
                assert site.seen == [] and model.asked == []
                assert await js("!begin.disabled && halt.disabled")

            # Allowing a private window reloads the extension and closes its pages, so the
            # rest happens in a panel opened afterwards.
            async with JSONSocket(
                base + settings["targetId"], {"Runtime.evaluate", "Target.createTarget"}, 30
            ) as page:
                # Chrome switches an unpacked extension off when it reloads, unless developer mode is on.
                await script(page)(
                    "chrome.developerPrivate.updateProfileConfiguration({inDeveloperMode: true})"
                )
                await script(page)(
                    "chrome.developerPrivate.updateExtensionConfiguration("
                    f"{{extensionId: {json.dumps(extension)}, incognitoAccess: true}})"
                )
                # Wait until the reloaded extension is switched on again before opening its panel.
                for _ in range(100):
                    if await script(page)(
                        f"chrome.developerPrivate.getExtensionInfo({json.dumps(extension)})"
                        ".then(info => info.state === 'ENABLED' && info.incognitoAccess.isActive)"
                    ):
                        break
                    await asyncio.sleep(0.2)
                await page.dwell(2)
                notes.append(
                    " The extension after the change: "
                    + str(
                        await script(page)(
                            "chrome.developerPrivate.getExtensionsInfo().then(all => JSON.stringify("
                            "all.map(e => [e.id, e.name, e.state, e.incognitoAccess, e.disableReasons,"
                            " e.runtimeErrors?.map(r => r.message), e.manifestErrors?.map(r => r.message)])))"
                        )
                    )
                    + f" Expected id {extension}."
                )
                panel = await page.call(
                    "Target.createTarget", {"url": f"chrome-extension://{extension}/panel.html"}
                )
                await page.dwell(2)

            async with JSONSocket(base + panel["targetId"], {"Runtime.evaluate"}, 30) as channel:
                js = script(channel)
                until, ask = helpers(js)
                await until("!!globalThis.chrome?.extension", "panel loaded")
                await until(
                    "chrome.extension.isAllowedIncognitoAccess()"
                    ".then(yes => yes && !begin.disabled && modelName.value === 'second')",
                    "allowed, and the saved model is back",
                )

                # The task of step 2: two links to the answer, and the answer names its page.
                model.script = to_the_answer
                await ask(f"Start at {site.address}/ and say when the parcel office is closed.")
                await until(outcome("It is closed on 1 January."), "the answer")
                assert await js("outcome.querySelector('a').href") == site.address + "/holiday"
                assert await js(steps) == ['click "Opening hours"', 'click "Holiday hours"']
                assert [m["model"] for m in model.asked] == ["second"] * 3
                # The answer was judged once, on the task, the pages that were read and the result.
                (judged,) = model.judged
                assert judged.startswith("<task>\nStart at "), judged
                assert "<page_read>\nPage: Opening hours" in judged, judged
                assert "Closed on 1 January." in judged, judged
                assert judged.endswith(
                    "<final_result>\nIt is closed on 1 January.\n</final_result>"
                )
                pages = [line for line in site.seen if line.split()[1] in PAGES]
                assert pages == ["GET /", "GET /hours", "GET /holiday"]
                # The clicks were real input, and the page was in a private window.
                clicks = [line for line in site.seen if "clicked" in line]
                assert clicks == [
                    "POST /clicked?trusted=true&on=/",
                    "POST /clicked?trusted=true&on=/hours",
                ]
                assert (
                    await js(
                        "chrome.windows.getAll().then(all => all.filter(w => w.incognito).length)"
                    )
                    == 1
                )
                # When the task is over the host lets go of the page, and another can start.
                await until(f"{attached}.then(n => n === 0)", "debugger detached")
                assert await js("!begin.disabled && halt.disabled && agentState.textContent === ''")
                # Not a pass or fail: a measurement for rule 11, shown in the test summary.
                await asyncio.sleep(2)
                heights = [line.split("?", 1)[1] for line in site.seen if "/height?" in line]
                warnings.warn(
                    f"Heights a page saw during and after a task: {heights}", stacklevel=1
                )

                # Stop works halfway through: the model is still thinking about the second page.
                site.seen.clear()
                model.asked.clear()
                waiting = threading.Event()

                def slow(prompt):
                    if "Page: Opening hours" in prompt:
                        waiting.set()
                        model.hold.clear()
                        model.hold.wait(60)
                    return to_the_answer(prompt)

                model.script = slow
                await ask(f"Start at {site.address}/ and say when the parcel office is closed.")
                await until("!halt.disabled", "running")
                assert await asyncio.to_thread(waiting.wait, 40)
                await js("halt.click()")
                await until(outcome("Stopped."), "stopped")
                model.hold.set()
                await asyncio.sleep(2)
                assert "GET /holiday" not in site.seen
                await until(f"{attached}.then(n => n === 0)", "debugger detached after stop")
                assert await js("!begin.disabled && halt.disabled")

                # A judge that says no twice: the person is told Peach is not sure, and is not given an answer.
                model.judged.clear()
                model.script = to_the_answer
                model.judge = lambda prompt: json.dumps(
                    {"success": False, "failure_reason": "The holiday page does not say so."}
                )
                await ask(f"Start at {site.address}/ and say when the parcel office is closed.")
                await until(
                    outcome(
                        "Peach needs you: I am not sure. What I had was: It is closed on 1 January. "
                        "The check said: The holiday page does not say so."
                    ),
                    "an unsure answer",
                )
                assert len(model.judged) == 2
                assert await js("!begin.disabled && halt.disabled")
                model.judge = lambda prompt: '{"success": true}'

                # With no address in the task Peach asks for one, and the reply starts the job.
                # The model may ask the person too, and Yes and No reach it.
                site.seen.clear()
                model.asked.clear()

                def asks(prompt):
                    if 'ask "Shall I open the newsletter?": no' in prompt:
                        return finish("Left it there.")
                    if 'ask "Shall I read the opening hours?": yes' in prompt:
                        return json.dumps({"action": "ask", "text": "Shall I open the newsletter?"})
                    return json.dumps({"action": "ask", "text": "Shall I read the opening hours?"})

                model.script = asks
                await ask("When is the parcel office closed?")
                await until(
                    "!answerForm.hidden && question.textContent.includes('Which page')",
                    "asked for a page",
                )
                await js(
                    f"answer.value = {json.dumps(site.address + '/')}; answerForm.requestSubmit()"
                )
                await until(
                    "!answerForm.hidden && question.textContent === 'Shall I read the opening hours?'",
                    "first question",
                )
                await js("answerYes.click()")
                await until(
                    "!answerForm.hidden && question.textContent === 'Shall I open the newsletter?'",
                    "second question",
                )
                await js("answerNo.click()")
                await until(outcome("Left it there."), "finished after the answers")
                assert await js("answerForm.hidden")

                # The model is told what is ticked, and which of two controls with one name is which.
                site.seen.clear()

                def picks_the_red_one(prompt):
                    if "Page: Shop" in prompt:
                        assert re.search(r'^e\d+ checkbox "In stock" \(ticked\)$', prompt, re.M), (
                            prompt
                        )
                        assert re.search(r'^e\d+ link "Details" in "Blue kettle"$', prompt, re.M), (
                            prompt
                        )
                        assert 'link "Hidden offer"' not in prompt, prompt
                        return click(prompt, "link", "Details", "Red kettle")
                    assert "The red kettle costs 30." in prompt, prompt
                    return finish("It costs 30.")

                model.script = picks_the_red_one
                await ask(f"Start at {site.address}/shop and say what the red kettle costs.")
                await until(outcome("It costs 30."), "the red kettle")
                assert await js("outcome.querySelector('a').href") == site.address + "/red"
                assert "GET /blue" not in site.seen

                # A hidden tick box is used through its label, and a wrapped link is still found.
                def ticks_then_follows(prompt):
                    if "Page: Red kettle" in prompt:
                        return finish("Wrapped, and it costs 30.")
                    if 'checkbox "Gift wrap" (ticked)' in prompt:
                        assert "Gift wrap is on." in prompt, prompt
                        return click(prompt, "link", "Red kettle page")
                    assert 'checkbox "Gift wrap" (not ticked)' in prompt, prompt
                    return click(prompt, "checkbox", "Gift wrap")

                model.script = ticks_then_follows
                await ask(
                    f"Start at {site.address}/wrap, ask for gift wrap and say what the red kettle costs."
                )
                await until(
                    outcome("Wrapped, and it costs 30."), "the hidden tick box and the wrapped link"
                )
                assert await js(steps) == ['click "Gift wrap"', 'click "Red kettle page"']

                # Sending a form is not part of step 2. The host refuses, and nothing reaches the site.
                site.seen.clear()

                def subscribes(prompt):
                    if "Page: Parcel office" in prompt:
                        return click(prompt, "link", "Newsletter")
                    return click(prompt, "button", "Subscribe")

                model.script = subscribes
                await ask(f"Start at {site.address}/ and subscribe me to the newsletter.")
                await until(outcome("Peach needs you:"), "refused to send the form")
                assert (
                    'click "Subscribe": not allowed. It sends a form, and this job does not allow that.'
                    in await js(steps)
                )
                assert not [line for line in site.seen if line.startswith("POST /subscribe")]

                # Issue 2: typing, emptying a field, choosing from a list, hovering and a key, all in
                # a real page. The page reports each input it received and whether it was real.
                site.seen.clear()
                desk = in_turn(
                    lambda p: step(p, "textbox", "Your name", action="type", text="Sam Lee"),
                    lambda p: step(p, "textbox", "City", action="type", text="York", clear=True),
                    lambda p: step(p, "textbox", "Code", action="type", text="A1B2"),
                    lambda p: step(p, "combobox", "Size", action="select", option="Medium"),
                    lambda p: step(p, "button", "Delivery", action="hover"),
                    lambda p: step(p, "textbox", "Find", action="type", text="kettle"),
                    lambda p: step(p, "textbox", "Find", action="press", key="Enter"),
                    # A card's number is the person's to fill in: the agent does not propose it.
                    lambda p: step(p, "textbox", "Card number", action="type", text="4111"),
                    lambda p: finish("The desk is filled in."),
                )
                model.script = desk
                await ask(f"Start at {site.address}/desk and fill in the order desk.")
                await until(outcome("The desk is filled in."), "the desk was filled in")
                assert await js(steps) == [
                    'type "Your name": Sam Lee',
                    'type "City": York',
                    'type "Code": A1B2',
                    'select "Size": Medium',
                    'hover "Delivery"',
                    'type "Find": kettle',
                    'press "Find" Enter',
                ], await js(steps)
                seen = [line.removeprefix("POST /") for line in site.seen]
                # Every key was a real one, one character at a time.
                assert "typed?in=who&is=Sam%20Lee&trusted=true" in seen, seen
                assert [s for s in seen if s.startswith("typed?in=who")][
                    0
                ] == "typed?in=who&is=S&trusted=true"
                # "Leeds" was emptied with a real Backspace before York went in.
                assert "key?in=city&is=Backspace&trusted=true" in seen, seen
                assert [s for s in seen if s.startswith("typed?in=city")][
                    -1
                ] == "typed?in=city&is=York&trusted=true"
                # The page kept no digits of "A1B2", and the receipt said so: the model was told.
                assert 'type "Code": A1B2 (the field does not hold it)' in desk.shown[3], (
                    desk.shown[3]
                )
                assert 'type "Your name": Sam Lee (' not in desk.shown[3], desk.shown[3]
                # The list shows what is chosen, the hover and the key did what a person's would.
                # The page was told of the choice. It is the one input that is set, not pressed:
                # the browser draws that menu outside the page. The next look does not repeat it (rule 6).
                assert "chose?in=size&is=Medium&trusted=false" in seen, seen
                assert 'selected: "' not in desk.shown[4], desk.shown[4]
                assert "Free delivery over 20." in desk.shown[5], desk.shown[5]
                assert "hover?in=tip&is=&trusted=true" in seen, seen
                assert "key?in=seek&is=Enter&trusted=true" in seen, seen
                assert "Looking for kettle" in desk.shown[7], desk.shown[7]
                # Nothing was typed into the card field, and the model was told why.
                assert not [s for s in seen if s.startswith("typed?in=card")], seen
                assert "Only the person fills those in" in desk.shown[8], desk.shown[8]

                # Enter in a form's field sends the form. That is not part of this job either.
                site.seen.clear()
                news = in_turn(
                    lambda p: click(p, "link", "Newsletter"),
                    lambda p: step(p, "textbox", "Email", action="type", text="sam@example.org"),
                    lambda p: step(p, "textbox", "Email", action="press", key="Enter"),
                    lambda p: step(p, "textbox", "Email", action="press", key="Enter"),
                    lambda p: step(p, "textbox", "Email", action="press", key="NumpadEnter"),
                )
                model.script = news
                await ask(f"Start at {site.address}/ and subscribe me to the newsletter.")
                await until(outcome("Peach needs you:"), "refused to send the form with Enter")
                assert [
                    s for s in await js(steps) if s.startswith('press "Email" Enter: not allowed.')
                ]
                assert not [line for line in site.seen if line.startswith("POST /subscribe")]

                # Several steps in one turn of the model, each a real input, with one receipt.
                site.seen.clear()
                model.asked.clear()
                together = in_turn(
                    lambda p: json.dumps(
                        {
                            "action": "batch",
                            "steps": [
                                {
                                    "action": "type",
                                    "ref": ref(p, "textbox", "Your name"),
                                    "text": "Ada",
                                },
                                {
                                    "action": "type",
                                    "ref": ref(p, "textbox", "City"),
                                    "text": "Hull",
                                    "clear": True,
                                },
                                {
                                    "action": "select",
                                    "ref": ref(p, "combobox", "Size"),
                                    "option": "Large",
                                },
                            ],
                        }
                    ),
                    lambda p: finish("Three fields are filled in."),
                )
                model.script = together
                await ask(f"Start at {site.address}/desk and fill in the order desk.")
                await until(outcome("Three fields are filled in."), "the batch was carried out")
                assert await js(steps) == [
                    'type "Your name": Ada',
                    'type "City": Hull',
                    'select "Size": Large',
                ]
                assert len(model.asked) == 2, len(model.asked)
                seen = [line.removeprefix("POST /") for line in site.seen]
                assert "typed?in=who&is=Ada&trusted=true" in seen, seen
                assert "typed?in=city&is=Hull&trusted=true" in seen, seen
                assert "chose?in=size&is=Large&trusted=false" in seen, seen
                assert (
                    '- batch "3 steps": type "Your name": Ada; type "City": Hull; select "Size": Large\n'
                    in together.shown[1]
                )

                # Two pages read at the same time, without pressing through to either.
                site.seen.clear()
                model.asked.clear()

                def both(prompt):
                    refs = re.findall(r'^(e\d+) link "Details"', prompt, re.M)
                    assert len(refs) == 2, prompt
                    return json.dumps({"action": "get", "refs": refs})

                private_tabs = (
                    "chrome.tabs.query({}).then(all => all.filter(tab => tab.incognito).length)"
                )
                tabs_before = await js(private_tabs)
                compared = in_turn(both, lambda p: finish("The blue kettle is cheaper, at 20."))
                model.script = compared
                await ask(f"Start at {site.address}/shop and say which kettle is cheaper.")
                await until(outcome("The blue kettle is cheaper, at 20."), "two pages were read")
                assert sorted(await js(steps)) == ['get "Details"', 'get "Details"']
                assert len(model.asked) == 2, len(model.asked)
                assert "The red kettle costs 30." in compared.shown[1], compared.shown[1]
                assert "The blue kettle costs 20." in compared.shown[1], compared.shown[1]
                assert "Page: Shop" in compared.shown[1], compared.shown[1]
                pages = sorted(line for line in site.seen if line.split()[1] in PAGES)
                assert pages == ["GET /blue", "GET /red", "GET /shop"], pages
                assert not [line for line in site.seen if "clicked" in line], site.seen
                # The two pages that were only read are closed again. The agent's own page stays.
                assert await js(private_tabs) == tabs_before + 1

                # A step that is hard to take back, hidden among others. The agent would stop it
                # first, so this goes straight to the host, as a faulty or hostile agent's would.
                # The guard refuses all of it: nothing is typed and nothing is pressed.
                await until(f"{attached}.then(n => n === 0)", "debugger detached")
                site.seen.clear()
                model.hold.clear()
                await js(
                    "import('./host.js').then(({Session}) => {"
                    " const fed = [], shown = [];"
                    f" const s = new Session({{model: {{address: {json.dumps(model.address)},"
                    f" key: {json.dumps(model.key)}, name: 'second'}}, show: (kind, data) => shown.push(data.text)}});"
                    " const feed = s.feed.bind(s);"
                    " s.feed = event => /^p-(smuggled|plain)$/.test(event.proposal) ? fed.push(event) : feed(event);"
                    " globalThis.direct = {s, fed, shown};"
                    f" s.start({json.dumps(f'Start at {site.address}/account and say what the page is for.')});"
                    " return true })"
                )
                await until(
                    "!!direct.s.page || direct.s.over", "the host looked at the account page"
                )
                smuggled = await js(
                    "(async () => {"
                    " const {s, fed, shown} = direct;"
                    " const of = name => s.page.elements.find(e => e.name === name).ref;"
                    " const type = {action: 'type', ref: of('Nickname'), text: 'Sam'};"
                    " const batch = (id, steps) => ({type: 'proposal', id, observation: s.page.id, action: 'batch', steps});"
                    " await s.propose(batch('p-smuggled', [type, {action: 'click', ref: of('Close my account')}]));"
                    " await s.propose(batch('p-plain', [type]));"
                    " s.stop();"
                    " return {fed, shown};"
                    "})()"
                )
                model.hold.set()
                assert smuggled["fed"][0] == {
                    "type": "decision",
                    "proposal": "p-smuggled",
                    "decision": "denied",
                }
                assert smuggled["shown"][0].startswith("2 steps together: not allowed."), smuggled
                # The same batch without the hidden step is carried out, so it was that step.
                assert smuggled["fed"][1] == {
                    "type": "decision",
                    "proposal": "p-plain",
                    "decision": "ready",
                }
                assert smuggled["fed"][2]["steps"] == [
                    {"index": 0, "result": "applied", "effect": "changed", "matches": True}
                ]
                seen = [line.removeprefix("POST /") for line in site.seen]
                assert "closed" not in seen, seen
                assert [s for s in seen if s.startswith("typed")][-1] == "typed?in=nick&is=Sam", (
                    seen
                )
        finally:
            await process.close()
