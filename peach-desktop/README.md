# peach-desktop

Desktop browser host module and Chrome Companion extension.

## Contents

- [`extension/`](extension/) — Unpacked Chrome Companion extension (`manifest.json`, `browser.js`, `observation.js`, `panel.html`, `panel.js`, `panel.css`, `worker.js`, `peach.png`). Loaded by `peach companion` via [`../peach-scan/src/peach/companion.py`](../peach-scan/src/peach/companion.py) and bundled into release archives by [`../peach-release/build-stage2.sh`](../peach-release/build-stage2.sh).

## Responsibilities & Boundaries

- `extension/observation.js` produces the v1 observation contract defined in [`../peach-code/README.md`](../peach-code/README.md) and validates heading proposals locally.
- `extension/browser.js` encapsulates Chrome-specific tab and scripting calls.
- The isolated reader (`../peach-scan/src/peach/reader.py`) remains separate with no live control surface.
- [ADR-0004](../docs/decisions/ADR-0004-chromium-mac.md) selects plain Chromium on Mac. Preserve the [macOS WebView host](macos/) for reference and pause work on it.
