# peach-desktop

Desktop browser host module and Chrome Companion extension.

## Contents

- [`extension/`](extension/) — Unpacked Chrome Companion extension (`manifest.json`, `browser.js`, `observation.js`, `panel.html`, `panel.js`, `panel.css`, `worker.js`, `peach.png`). Loaded by `peach companion` via [`../peach-scan/src/peach/companion.py`](../peach-scan/src/peach/companion.py) and bundled into release archives by [`../peach-release/build-stage2.sh`](../peach-release/build-stage2.sh).

## Responsibilities & Boundaries

- `extension/observation.js` produces the v1 observation contract defined in [`../peach-code/README.md`](../peach-code/README.md) and validates heading proposals locally.
- `extension/browser.js` encapsulates Chrome-specific tab and scripting calls.
- The isolated reader (`../peach-scan/src/peach/reader.py`) remains separate with no live control surface.
- Full desktop browser host implementation (macOS / cross-platform Chromium or native host wired to `peach-code` v2.1 + `peach-agent` `PeachAgent.framework` / `HostGuard`) builds inside this directory without committing generated `.mjs` build blobs or unverified engine lockfile spikes.
