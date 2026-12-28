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
| Chromium Embedded, Java | `peach-desktop/engines/jcef` | `gradle test` there, Linux under `xvfb-run`. The Maven package `me.friwi:jcefmaven` fetches the engine | Compiles. First run pending |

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
- *Read, not run:* Chromium has its own way to click and run scripts from inside the
  browser, which Brave also uses. No debugger, no bar.

## What we do not know yet

- Whether each engine passes check 4 and check 5.
- How any of them behaves on live shopping sites.
- What it costs to keep a fork of a full browser up to date.
