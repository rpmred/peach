# The desktop engine test bed

Peach has not chosen the engine its desktop browser is built on. This folder is how it
finds out: several engines, each asked the same things, each kept building every week.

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
| WebKit on a Mac | `peach-desktop/Sources` | `swift test` in `peach-desktop`, on `macos-26` | Compiles. First run pending |
| Chromium Embedded, Java | `peach-desktop/engines/jcef` | `gradle test` there, on Linux under `xvfb-run` and on Windows. The Maven package `me.friwi:jcefmaven` fetches the engine | **Fails** (run 52332037022). Windows: opens the page, then its in-program DevTools call never answers. Linux: hangs when the first client is made. Cause not found |
| Electron | `peach-desktop/engines/electron` | `npm install` then `npx electron .` there. Linux needs `xvfb-run` and a window manager (`openbox`) | **Passes all six on Linux and Windows** (run 52332037022). Mac: no runner yet |
| WebKit on Linux (GTK) | `peach-desktop/engines/webkitgtk` | `apt install python3-gi gir1.2-webkit2-4.1 xdotool`, then `python3 test.py` under `xvfb-run` with a window manager | Written. First run pending. The press comes from the display server, not from inside the program |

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

- Whether each engine passes check 4 and check 5.
- How any of them behaves on live shopping sites.
- What it costs to keep a fork of a full browser up to date.
