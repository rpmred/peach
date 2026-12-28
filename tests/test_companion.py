import asyncio
import json
import struct
import subprocess
import threading
from pathlib import Path
from types import SimpleNamespace

import pytest
from jsonschema import Draft202012Validator

from peach import companion, reader
from peach.client import chromium_executable
from peach.errors import CDPError, ConfigurationError
from peach.lab import serve


CONTRACT = Path(__file__).resolve().parents[1] / "peach-code"
SCHEMA = json.loads((CONTRACT / "observation-v1.schema.json").read_text())
EXAMPLES = json.loads((CONTRACT / "examples.json").read_text())


def test_portable_observations():
    Draft202012Validator.check_schema(SCHEMA)
    schema = Draft202012Validator(SCHEMA)
    for example in EXAMPLES:
        schema.validate(example["observation"])
    live, _, preview = [item["observation"] for item in EXAMPLES]
    for invalid in (
        dict(live, version=2),
        dict(live, tabId=7),
        dict(live, url="https://example.org/?token=private"),
        dict(live, headings=[]),
        dict(preview, capabilities=["scrollToHeading"]),
        dict(preview, headings=live["headings"]),
    ):
        assert not schema.is_valid(invalid)


def frame(message):
    data = json.dumps(message).encode()
    return struct.pack("=I", len(data)) + data


def test_native_registration_and_protocol(tmp_path, monkeypatch):
    monkeypatch.setenv("HOME", str(tmp_path))
    with pytest.raises(ValueError):
        companion.install("bad id")
    setup = companion.install("a" * 32)
    manifest = json.loads(Path(setup["registered"]).read_text())
    origin = "chrome-extension://" + "a" * 32 + "/"
    assert manifest["allowed_origins"] == [origin]
    extension = Path(setup["load_unpacked"])
    config = json.loads((extension / "manifest.json").read_text())
    # The only addresses the extension may call are on this computer: the on-device model.
    assert config["host_permissions"] == ["http://127.0.0.1/*", "http://localhost/*"]
    # "debugger" drives the agent's own page with real input, and "storage" keeps the model's address.
    assert set(config["permissions"]) == {
        "activeTab", "scripting", "sidePanel", "nativeMessaging", "debugger", "storage"
    }  # fmt: skip
    assert (extension / config["side_panel"]["default_path"]).is_file()
    assert subprocess.run([manifest["path"], "untrusted"]).returncode == 2
    digest = "f" * 64
    (companion.home() / "malicious.sha256").write_text(digest)
    request = frame(
        dict(
            action="inspect",
            scripts=[
                {"url": "https://js.hcaptcha.com/api.js"},
                {"sha256": digest},
                {"indicators": ["key-event", "outbound-api"]},
            ],
        )
    )
    response = subprocess.run(
        [manifest["path"], origin], input=request, stdout=subprocess.PIPE, check=True, timeout=15
    ).stdout
    assert len(response) - 4 == struct.unpack("=I", response[:4])[0]
    a, b, c = json.loads(response[4:])["scripts"]
    assert a["products"] == ["hCaptcha"] and a["classification"] == "unknown"
    assert b["classification"] == "known-malicious"
    assert c["classification"] == "review"
    assert not (companion.home() / "scripts.sqlite3").exists()


@pytest.mark.parametrize("disconnect", [True, False])
async def test_stop_and_disconnect_tear_down_work(tmp_path, monkeypatch, disconnect):
    started = asyncio.Event()
    closed = asyncio.Event()

    async def read(url):
        started.set()
        try:
            await asyncio.sleep(90)
        finally:
            closed.set()

    monkeypatch.setattr(companion, "read_page", read)
    incoming = asyncio.StreamReader()
    sent = []
    worker = asyncio.create_task(companion.serve(incoming, sent.append, tmp_path))
    message = frame(dict(action="read", authorized=True, url="https://shop.test/"))
    incoming.feed_data(message)
    await asyncio.wait_for(started.wait(), 2)
    incoming.feed_data(message)
    if not disconnect:
        incoming.feed_data(frame(dict(action="stop")))
    incoming.feed_eof()
    await asyncio.wait_for(worker, 3)
    assert closed.is_set() and sent[0]["status"] == "busy"
    assert disconnect or sent[-1]["status"] == "stopped"


async def test_no_arbitrary_actions_or_unapproved_reads(tmp_path):
    for message in ({"action": "evaluate"}, {"action": "read", "url": "https://shop.test/"}):
        incoming = asyncio.StreamReader()
        incoming.feed_data(frame(message))
        incoming.feed_eof()
        with pytest.raises(ValueError):
            await companion.serve(incoming, None, tmp_path)


@pytest.mark.parametrize(
    "url",
    [
        "https://127.0.0.1/",
        "http://example.test/",
        "https://user@example.test/",
        "https://a.test/p?q=secret",
        "https://a.test/#token",
        "https://internal.local/",
        "https://a.test:8080/",
        "file:///etc/hosts",
        "https://a.test\\bad/",
    ],
)
async def test_reject_unsafe_reader_destinations(url):
    with pytest.raises(ConfigurationError):
        await reader.validate_target(url)


@pytest.fixture
def local_page():
    server = serve()
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        yield f"http://127.0.0.1:{server.server_address[1]}/"
    finally:
        server.shutdown()
        server.server_close()
        thread.join()


async def test_isolated_reader(local_page, monkeypatch):
    if not chromium_executable(SimpleNamespace(browser_executable="")):
        pytest.skip("Chrome required")

    async def loopback(url):
        assert url.startswith(local_page)
        return "127.0.0.1", "127.0.0.1"

    monkeypatch.setattr(reader, "validate_target", loopback)
    result = await reader.read_page(local_page)
    assert result["status"] == "ready"
    assert result["headings"] == ["Peach detector laboratory"]
    assert result["title"] == "Authorized measurement lab"
    assert "loopback" in result["preview"]
    assert await reader.read_page(local_page + "limited") == {"status": "blocked", "code": 429}
    with pytest.raises(CDPError):
        await reader.read_page(local_page + "redirect")


@pytest.mark.parametrize("code", [401, 403, 429])
async def test_denial_does_not_wait_for_body(code, monkeypatch):
    if not chromium_executable(SimpleNamespace(browser_executable="")):
        pytest.skip("Chrome required")

    # Keep the HTTP body incomplete until the browser disconnects. The reader
    # must still tell the panel to discard any remaining queued URLs.
    async def denied(stream, writer):
        try:
            await stream.readuntil(b"\r\n\r\n")
            writer.write(
                f"HTTP/1.1 {code} Denied\r\nContent-Type: text/html\r\n"
                "Content-Length: 100000\r\n\r\n".encode()
                + b"<html>"
                + b" " * 4096
            )
            await writer.drain()
            await stream.read()
        except (asyncio.IncompleteReadError, ConnectionError):
            pass
        finally:
            writer.close()

    async with await asyncio.start_server(denied, "127.0.0.1", 0) as server:
        url = f"http://127.0.0.1:{server.sockets[0].getsockname()[1]}/"

        async def loopback(target):
            assert target == url
            return "127.0.0.1", "127.0.0.1"

        monkeypatch.setattr(reader, "validate_target", loopback)
        assert await reader.read_page(url) == {"status": "blocked", "code": code}


@pytest.fixture
def short_profile_root():
    import tempfile

    with tempfile.TemporaryDirectory(prefix="pc-", dir="/tmp") as directory:
        yield Path(directory).resolve()


async def test_unpacked_extension_in_chrome(short_profile_root, local_page, monkeypatch):
    import hashlib
    import os
    import shlex
    import shutil

    from peach.cdp import BrowserProcess, JSONSocket, wait_discovery

    if not (binary := os.getenv("PEACH_TEST_EXTENSION")):
        pytest.skip("Dedicated Chrome for Testing job")
    tmp_path = short_profile_root
    folder = tmp_path.resolve() / "extension"
    shutil.copytree(companion.install()["load_unpacked"], folder)
    config = folder / "manifest.json"
    manifest = json.loads(config.read_text())
    # Simulate the temporary activeTab grant for this test server only.
    manifest["host_permissions"] = ["http://127.0.0.1/*"]
    config.write_text(json.dumps(manifest))
    digest = hashlib.sha256(os.fsencode(folder)).digest()[:16]
    extension_id = "".join(chr(97 + int(d, 16)) for d in digest.hex())
    # Chrome needs the runner's regular home for system services. Give just
    # the native host a private home so clearing test data cannot touch user files.
    with monkeypatch.context() as scoped:
        scoped.setenv("HOME", str(tmp_path))
        setup = companion.install(extension_id)
    launcher = Path(json.loads(Path(setup["registered"]).read_text())["path"])
    launcher.write_text(
        launcher.read_text().replace(
            "#!/bin/sh\n", "#!/bin/sh\nexport HOME=" + shlex.quote(str(tmp_path)) + "\n"
        )
    )
    profile = tmp_path / "profile"
    registry = profile / "NativeMessagingHosts"
    registry.mkdir(parents=True)
    shutil.copy(setup["registered"], registry)
    process = BrowserProcess(Path(binary), profile, 0)
    process.arguments.append("--use-mock-keychain")
    process.arguments.extend(
        [f"--load-extension={folder}", f"--disable-extensions-except={folder}"]
    )
    await process.start()
    try:
        endpoint = await wait_discovery(0, process, 45)
        async with JSONSocket(endpoint, {"Page.navigate", "Target.createTarget"}, 30) as page:
            visit = await page.call("Page.navigate", {"url": local_page})
            assert not visit.get("errorText"), visit
            opened = await page.call(
                "Target.createTarget",
                {"url": f"chrome-extension://{extension_id}/panel.html", "background": True},
            )
            panel = endpoint.rsplit("/", 1)[0] + "/" + opened["targetId"]
            await page.dwell(1)
        async with JSONSocket(panel, {"Runtime.evaluate"}, 15) as channel:

            async def js(expression):
                answer = await channel.call(
                    "Runtime.evaluate",
                    {"expression": expression, "returnByValue": True, "awaitPromise": True},
                )
                assert "exceptionDetails" not in answer, answer
                return answer["result"].get("value")

            async def until(expression):
                for _ in range(300):
                    if await js(expression):
                        return
                    await asyncio.sleep(0.1)
                pytest.fail(
                    str(
                        await js(
                            "chrome.tabs.query({}).then(t => [location.href,document.body?.innerText,t])"
                        )
                    )
                )

            await until("document.getElementById('connection')?.textContent === 'Local'")
            await js(
                "chrome.tabs.query({currentWindow:true}).then(t => "
                "chrome.tabs.update(t.find(x => x.url?.startsWith('http://127.0.0.1:')).id,"
                "{active:true}))"
            )
            await until(
                "chrome.tabs.query({active:true,currentWindow:true}).then("
                "([t]) => t?.status==='complete' && t.url?.startsWith('http://127.0.0.1:'))"
            )
            await js("document.getElementById('inspect').click()")
            await until(
                "document.getElementById('snapshot').textContent.includes('3 of 3 scripts')"
            )
            assert "Peach detector laboratory" in await js("document.body.innerText")
            assert await js("document.querySelectorAll('#snapshot .jump').length") == 1
            schema = Draft202012Validator(SCHEMA)
            live = await js("snapshot.observation")
            schema.validate(live)
            assert live["kind"] == "live"
            assert live["capabilities"] == ["scrollToHeading"]
            schema.validate(
                await js("previewObservation({title:'Draft',preview:'Excerpt',headings:['A']})")
            )
            for example in EXAMPLES:
                for request in example["requests"]:
                    args = [example["observation"], request["id"], request["ref"]]
                    assert await js(f"checkHeading(...{json.dumps(args)})") == request["decision"]

            # Keep the original tab active. An activation in another window is unrelated.
            await js("activated({windowId: reviewing.windowId + 1, tabId: -1})")
            assert await js("snapshot.observation.id") == live["id"]

            # Move the heading offscreen, exercise a real scroll, then replace it
            # with an identical-looking node. An old reference must not follow it.
            async def in_page(body):
                return await js(
                    "chrome.scripting.executeScript({target:snapshot.target,func:()=>{"
                    + body
                    + "}}).then(([frame])=>frame.result)"
                )

            await in_page("document.body.style.cssText='padding-top:3000px;height:7000px'")
            await js("document.querySelector('#snapshot .jump').click()")
            await until(
                "chrome.scripting.executeScript({target:snapshot.target,"
                "func:()=>scrollY>0}).then(([frame])=>frame.result)"
            )
            await in_page(
                "scrollTo(0,0);const h=document.querySelector('h1');"
                "h.replaceWith(h.cloneNode(true))"
            )
            assert await js("scrollToHeading(()=>snapshot,snapshot.observation.id,'0')") == "stale"
            assert await in_page("return scrollY") == 0
            await js("ui.snapshot.querySelector('.jump').click()")
            await until("snapshot === null && ui.notice.textContent.includes('changed')")

            # Hold an actual inspection immediately before posting metadata, then
            # clear. No earlier result may recreate history after the delete.
            await js("""(() => {
                const observe = observeTab;
                window.held = false;
                observeTab = async (...args) => {
                    const result = await observe(...args);
                    observeTab = observe;
                    await new Promise(resolve => { window.resumeReview = resolve; held = true; });
                    return result;
                };
                ui.remember.checked = true;
                window.reviewDone = ui.inspect.onclick();
            })()""")
            await until("window.held")
            assert await js("""(() => {
                ui.forget.click();
                resumeReview();
                return ui.inspect.disabled && ui.forget.disabled;
            })()""")
            await js("window.reviewDone")
            await until("ui.notice.textContent === 'History cleared.'")
            await js("ui.inspect.click()")
            await until("ui.snapshot.textContent.includes('seen 1×')")
            assert "seen 2×" not in await js("ui.snapshot.textContent")
            assert await js("snapshot.observation.id") != live["id"]
            await in_page("history.pushState({}, '', '/next')")
            await until("snapshot === null && ui.snapshot.childElementCount === 0")
            assert await js("""(() => {
                active = new URL('https://example.test/');
                pending.push(new URL('https://other.test/'));
                receive({status:'blocked', code:429});
                return !active && !pending.length && ui.results.textContent.includes('429');
            })()""")
            # Exercise user controls synchronously, before the native host refuses
            # these private destinations. No network request is permitted.
            assert await js("""(() => {
                for (const n of [1,2]) {
                    ui.url.value = 'https://127.0.0.1/' + n;
                    ui.request.requestSubmit();
                }
                ui.pause.click();
                const queued = paused && pending.length === 1;
                ui.pause.click();
                ui.stop.click();
                return queued && stopping && pending.length === 0;
            })()""")
            await until("document.getElementById('progress').textContent === 'Stopped.'")
            # A local fixture result exercises the explicit handoff with an inert title.
            await js(
                "active = new URL(" + json.dumps(local_page) + ");"
                "receive({status:'ready', title:'<img src=x>', headings:[]})"
            )
            assert await js("document.querySelector('#results img') === null")
            await js("document.querySelector('#results button').click()")
            await until(
                "chrome.tabs.query({}).then(t => "
                "t.filter(item => (item.url || item.pendingUrl)?.startsWith('http://127.0.0.1:')).length===2)"
            )
    except Exception:
        if process.log:
            process.log.seek(0)
            print(process.log.read().decode(errors="replace")[-3000:])
        raise
    finally:
        await process.close()


async def test_real_cancel_reaps_browser_and_removes_profile(monkeypatch, local_page):
    if not chromium_executable(SimpleNamespace(browser_executable="")):
        pytest.skip("Chrome required")
    ready = asyncio.Event()
    spawned = []

    async def keep_open(port, browser, seconds):
        spawned.append((browser.process, browser.profile))
        ready.set()
        await asyncio.sleep(90)

    async def loopback(url):
        return "127.0.0.1", "127.0.0.1"

    monkeypatch.setattr(reader, "validate_target", loopback)
    monkeypatch.setattr(reader, "wait_discovery", keep_open)
    task = asyncio.create_task(reader.read_page(local_page))
    try:
        await asyncio.wait_for(ready.wait(), 20)
    finally:
        task.cancel()
        await asyncio.gather(task, return_exceptions=True)
    ((process, profile),) = spawned
    assert process.returncode is not None
    assert not profile.exists()
