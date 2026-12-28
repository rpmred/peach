# The desktop engine test bed

Peach has not chosen the engine its desktop browser is built on. This folder is how it
finds out: several engines, each asked the same things. They are built on every push to a
branch. The weekly build starts only when the workflow is on `main`, which it is not yet.

## What every engine is asked

One test, the same for all. It serves two small pages on this machine and checks that:

1. The engine opens a page and says how the site answered.
2. The unchanged `src/peach/extension/page.js` reads the page: title, text, the link.
3. The page's own scripts cannot see the reader or what it keeps.
4. A press at the place the reader names is real input: the page sees `isTrusted` true,
   and the link is followed.
5. The page saw no change of its own height while it was read and pressed.
6. No debugging port is open and no other program is driving the engine.

Each test also prints one line starting `ENGINE REPORT` with what the engine tells a page
about itself. That line is a record, not a pass or fail.

## The engines

| Engine | Where | How it is built and run | State |
|---|---|---|---|
| Chrome, as an extension | `src/peach/extension/chrome.js` | `test.yml`, Linux, Chrome for Testing | Runs. Fails check 5 (56 pixels) and needs a private window |
| WebKit on a Mac | `peach-desktop/Sources` | `swift test` in `peach-desktop`. Needs only Xcode's tools | **Passes all six**, 6 runs of 6 on the owner's Mac (macOS 27.3, Apple Silicon, 28 December 2026). Never run on GitHub: no Mac was given |
| Chromium Embedded, Java | `peach-desktop/engines/jcef` | `gradle test` there, on Linux under `xvfb-run` and on Windows. The Maven package `me.friwi:jcefmaven` fetches the engine | **Fails** (run 52332037022). Windows: opens the page, then its in-program DevTools call never answers. Linux: hangs when the first client is made. Cause not found |
| Chromium Embedded, Rust | `peach-desktop/engines/cefrs` | `cargo build` then `sh run.sh` there; Linux under `xvfb-run` with `openbox` and `--no-sandbox`. The crate `cef` 158.1.1 (tauri-apps/cef-rs). Its tool `export-cef-dir` downloads CEF's prebuilt archive (Chromium 158.0.8127.108) into `CEF_PATH`, as cef-rs's own workflow does | **Passes all six** on Linux and Windows, 18 runs of 18 on each (runs 52349662028, 52351089742 and 52351744636): half with CEF's own mouse calls, half with Chromium's input command. Passed first time. Sandbox off on both. Mac: not set up, it needs an app bundle |
| Electron | `peach-desktop/engines/electron` | `npm install` then `npx electron .` there. Linux needs `xvfb-run` and a window manager (`openbox`) | **Passes all six.** Windows 6 runs of 6. Linux 8 of 8 (run 52339109752) once the press waits for the page's first paint; before that it lost the press in 3 of 6. Mac: never run |
| WebKit on Linux (GTK) | `peach-desktop/engines/webkitgtk` | `apt install python3-gi gir1.2-webkit2-4.1 xdotool`, then `python3 test.py` under `xvfb-run` with a window manager | **Passes all six**, 3 runs of 3 (run 52338954888, fix by the mobile team). The press comes from the display server, not from inside the program |

To add an engine: write one class with `open`, `world`, `run`, `press`, and the test above,
add a job to `.github/workflows/desktop.yml`, and add a row here. Nothing is installed by
hand: if the workflow cannot build it from a clean machine, it is not in the test bed.

## What we believe so far, and why

Only things we ran ourselves go here, with the run. Things read from source are marked so.

- **An extension is not the product.** The page saw its height shrink by 56 pixels when a
  task began. Run 52318506599.
- **The page reader is one file for every engine.** It has no engine-specific call. Proven
  in Chrome (run 52324750424). WebKit and Chromium Embedded pending.
- **The agent needs nine things from an engine**, listed in `peach-desktop/AGENT.md`,
  section 5. Proven sufficient for looking, clicking, scrolling and going back in Chrome.
- **Electron can do all six from inside the program, on Linux and Windows.** The page saw a trusted
  click, could not see the reader, and saw no change of height. Run 52332037022. It took
  three fixes: no menu bar, a focused window before the page loads, and on Linux a window
  manager, because without one no window ever has the keyboard and the press is lost.
- **Electron names itself to every site** in its user agent (`Electron/45.8.2`). Rule 11
  says the browser never lies about what the person uses, so a browser built on it would
  have to be a real browser with a name of its own, not Electron pretending to be Chrome.
- **An adapter has to hold the reader's world between the look and the press.** WebKit
  forgets a named world as soon as nothing holds it, and every global with it (run
  52335280837). Holding it, here through a user script made for that world, fixes it (run
  52338954888). Found and fixed by the mobile team from WebKit's source. On Apple's WebKit
  the adapter holds the world in a property, and it kept its state in 6 runs of 6.
- **A press sent right after a page loads can be lost without a word.** Chromium drops
  input until the page's first paint. One green run proved nothing here: the same code
  passed 3 times in 6. Ask each engine several times before believing a pass.
- **Chromium Embedded through Java is not an easy route.** After four tries it has not
  got past its first DevTools call on Windows or its first client on Linux.
- **Chromium Embedded through Rust does all six from inside the program, on Linux and Windows.**
  Runs 52349662028 and 52351089742. The status comes from `CefLoadHandler::OnLoadEnd`. The
  reader's world is made with three DevTools commands sent through
  `CefBrowserHost::SendDevToolsMessage` on CEF's main thread, answered through a
  `CefDevToolsMessageObserver`: `Page.getFrameTree`, `Page.createIsolatedWorld`,
  `Runtime.evaluate`. No socket is behind them. The press works both through
  `SendMouseMoveEvent` and `SendMouseClickEvent` and through `Input.dispatchMouseEvent`. The
  window is CEF's own (Views), with no bars, and the page's height did not change: 800 on
  Linux, 681 on Windows.
- **It does not name itself.** Its user agent is Chrome's, `Chrome/158.0.0.0`, with nothing
  added, and `navigator.webdriver` is false. Rule 11 still asks for a name of our own.
- **The Java binding's hang is not in the engine.** The command the Java binding uses,
  `ExecuteDevToolsMethod`, answered here in 6 runs of 6 on each system, and so did CEF's
  Chrome style in place of the bare one, also 6 of 6 on each (run 52351089742). What differs in Java was not run and is a guess: there CEF's loop runs inside
  the Java program beside its window toolkit and the browser sits in a Java window, where
  here CEF has the main thread and makes its own window. The Java package is also an
  older engine (152).
- *Read, not run:* Chromium has its own way to click and run scripts from inside the
  browser, which Brave also uses. No debugger, no bar.

## Engines looked at and not added, with the reason

From reading on 28 December 2026, nothing run. Each can be revisited.

- **WebView2** (Windows, Edge) and **Qt WebEngine**: next to add, in that order.
- **Servo**: has input, script and back. No separate script world and no way to read how
  the site answered were found in its embedding API, and it builds from source.
- **Ladybird**: ships builds several times a week, but is driven only through WebDriver, from outside.
- **Firefox**: no way to embed it on a desktop, and its remote control sets `navigator.webdriver`.
- **wry / Tauri**: no script worlds, no input, no picture.
- **Full browsers to fork**: Brave (MPL-2.0) is the best reference for an agent without the
  debugger, on Chromium's own actor code. WebKit browsers on the Mac: Nook and Ora are
  GPL-3.0, DuckDuckGo's is Apache-2.0.

## What we do not know yet

- Anything about a Mac: no Apple Silicon job in this repository has ever been given a
  machine by GitHub, so WebKit on a Mac and Electron on a Mac have never run. The jobs now
  ask for an Intel Mac, which has worked here before.
- Whether WebKit passes check 4 and check 5 anywhere.
- How any of them behaves on live shopping sites.
- What it costs to keep a fork of a full browser up to date.
