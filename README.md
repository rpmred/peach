<p align="center"><img src="src/peach/icon.png" width="160" alt="Peach"></p>

# Peach

Peach is a **research browser detector measurement and read-only snapshot project**. It is deliberately **not** an undetectability guarantee, a CAPTCHA solver, or a production-scraping evasion toolkit. It separates network/loaded-script observations from native V8 execution evidence, and always records protocol and engine provenance.

## Two modes

- **`scan`** is designed around native VisibleV8 Chromium running *natively* in Linux/amd64 Docker. Apple Silicon must select a genuine native x86_64 Linux Docker context; emulation is rejected. The controller is a direct async Python WebSocket CDP client with no Node/Playwright/Puppeteer dependency. Scanner command audits explicitly reject `Runtime.enable`, `Runtime.evaluate`, `Debugger.enable`, and `Page.addScriptToEvaluateOnNewDocument`.

- **`client`** executes a bounded, explicit JSON/YAML recipe with ordinary Chrome/Chromium, or a separately configured Firefox via direct WebDriver BiDi. It is a real browser but has a raw debugging control channel, a native/headless execution context, TLS/network/metadata exposure and ordinary plugin/native-object behavior. No canvas/audio/WebGL noise or OS/hardware spoofing is used. The optional client disclosure query is a disclosed `Runtime.evaluate` after dwell; this is never claimed to be undetectable.

Browser resource bodies come from a post-load `Page.getResourceContent` fallback, not a magical passive HAR that is unavailable by raw CDP. Source-buffer limitations and unavailable script bodies are retained as warnings; no network re-fetch occurs for fallback data. Screenshot is opt-in and bounded. Do not request it if your engine cannot return a frame in its deadline. Actual proof of this script-body path exists in the loopback Chrome tests, not a guarantee for all Chromium revisions.

Live sites require `--authorized`, an explicit hostname allowlist, robots consultation (scanner) and private/loopback opt-in. Recipes are finite and visit only explicit URLs; they don't chase arbitrary links, log into accounts, solve challenges, or bypass 401/403/429 responses. Observed HTTP/challenge statuses are logged rather than retried aggressively. Service Worker/probe detection, server-side response differences, native network and behavioral signals are not guarantees of a measurable oracle.

## Install

For macOS (Apple Silicon and Intel) and x86_64 Linux:

```sh
curl -fLO https://github.com/rpmred/peach/releases/latest/download/peach && chmod +x peach
./peach --version
```

`peach` is a first stage of about 700 bytes. On first run it downloads the second stage from the same GitHub release, checks it against the SHA-256 built into the first stage, unpacks it under `~/.cache/peach/<version>` and runs it. The second stage holds Python, Tk, Peach and its dependencies; Chrome is not included.

Every push to `main` runs [`release.yml`](.github/workflows/release.yml). It builds the next version (0.11, 0.12, …), runs it on Linux and an Intel Mac, uploads it as a prerelease, then downloads and runs the uploaded files.

GitHub often has no Apple Silicon runner free, so that archive goes out separately: [`release-apple-silicon.yml`](.github/workflows/release-apple-silicon.yml) runs it on an Apple Silicon Mac, uploads it and marks the release as latest. It tries after each release and every six hours. To do the same from your own Apple Silicon Mac, without waiting for GitHub:

```sh
loader/ship-apple-silicon.sh $(loader/awaiting-apple-silicon.sh)
```

## Develop and test

Python >= 3.11:

```sh
python3 -m venv .venv
.venv/bin/pip install -e '.[test]'
.venv/bin/peach --help
.venv/bin/pytest
.venv/bin/ruff check .
```

The tests use only loopback pages and synthetic native-log fixtures. They never hit production defense vendors and never produce real third-party detection claims. The Chrome test requires an explicitly available installed Chrome at the specified path (if absent, that test is skipped).

## Client snapshot recipe

JSON/YAML fields exactly match `ClientRecipe`; unknown fields are rejected. `authorized: true` is an operator attestation for the target. `allow_hosts` is exact host names, not wildcards or URL paths.

```yaml
version: 1
authorized: true
target: http://127.0.0.1:8765/
allow_hosts: [127.0.0.1]
allow_local: true
engine_family: chromium
# Explicit installed Chrome or PEACH_CHROMIUM. No Playwright fallback.
browser_executable: "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
screenshot: false
output: captures
budget:
  dwell_seconds: 8
  command_seconds: 20
  max_requests: 150
  max_body_bytes: 1048576
  max_total_bytes: 16777216
  max_trace_bytes: 67108864
```

Serve the synthetic lab deliberately:

```sh
.venv/bin/peach lab --port 8765
# in another terminal:
.venv/bin/peach client examples/lab.yaml
.venv/bin/peach analyze captures/<run-id> --output reports/lab
```

Add `--thumbnail` to `peach client` to float a tiny always-on-top view of the page while it loads. It relays Chrome's own `Page.startScreencast` frames, and those commands are listed in `cdp-commands.json`. The overlay has no title bar from the desktop: it is drawn in the icon's colours and has three buttons of its own, to close it, to collapse it to its strip, and to pause the picture. Drag it by the strip. On macOS the buttons are on the left and the corners are rounded; on Linux the buttons are on the right and the frame is square. Closing, collapsing or pausing it does not stop the capture. It works with Chromium recipes only, not Firefox or `scan`, and needs a Python with `tkinter`, which the released build includes.

### In-band hook / clean-realm lab (Hyperion-style A/B control)

The loopback lab exposes `/lab/lab-fixture-inband-hooks.html`, which links the two matched controls below. Both load the exact same `/lab/lab-sensor.js`; only the hooked page loads `/lab/inband-aspect-hook.js` first:

- `/lab/collector-clean.html` — clean-realm negative control. No wrappers. The sensor must report `tampered: false`, `tamperSignals: []`, run its Canvas/Web Worker fingerprint phase, and send the normal `/lab/beacon` POST.
- `/lab/collector-inband-hooked.html` — positive-control in-band aspect/descriptor wrapper modeled on Hyperion’s prototype interception pattern (self-contained, no npm dependency). The sensor must detect descriptor/toString/stack tampering, bail out before Phase 2, and send the truncated beacon.

`collector-inband-hooked.html` wraps `Navigator.prototype` getters, `HTMLCanvasElement.prototype.toDataURL`, and `Document.prototype.createElement` in the main realm. A same-origin `about:blank` iframe gives the sensor a clean child realm, so the sensor’s cross-realm `Function.prototype.toString` check defeats the main-window `WeakMap` cloak. The Blob Worker probe runs in another isolate.

`peach analyze` reads the captured POST body from the sealed `request_body` artifact and emits `sensor` summaries. Use the differential command to assert the clean/hooked contrast explicitly:

```sh
.venv/bin/peach differential captures/<clean-run-id> captures/<hooked-run-id> --output reports/diff
```

The differential report reports `clean_baseline_detected` / `hooked_early_bailout_detected`. When native VV8 traces from the real scanner are available, it also reports isolate IDs, origin values, host-operation counts by origin, and `to_data_url` operation presence. It deliberately does not claim that Chrome header/CDP behavior is undetectable; these controls test the lab scripts and the scanner’s observable evidence trail, not a production bot-defense verdict.

Outputs are per-run, schema-versioned and hashed: `manifest.json`, `artifacts.json`, `cdp-commands.json`, `network.json`, `page.html`, `page.json`, and return bodies. `analyze` never visits a remote site and validates hash/path integrity first. It distinguishes loaded and executed native trace evidence and may directly show capabilities; ordinary Chrome cannot be given invented native VV8 coverage.

Firefox accepts only `engine_family: firefox` with an explicit Firefox executable. It opens a direct BiDi endpoint and its probe uses `browsingContext.navigate` and `script.evaluate` after dwell. That protocol family is retained in provenance; no Selenium/Marionette fallback exists.

## Native VisibleV8 scanner (requires real engine)

The operator must build/provision a genuine supported [`VisibleV8`](https://github.com/wspr-ncsu/visiblev8) engine with documented Linux build requirements and pin an opaque local image by full SHA-256 digest:

```sh
peach doctor --engine-image YOUR_ORG/vv8@sha256:THE_LOCAL_64_HEX_DIGEST --remote-docker-context NATIVE_AMD64_CONTEXT
peach scan https://AUTHORIZED_SITE.example/
```

A deployable scanner image supplies:
- native chromium `/opt/chromium.org/chromium/chrome`, not a generic browser substitute;
- `Xvfb` 1920x1080x24 and `xdpyinfo`; `openbox`; Liberation and Noto emoji fonts;
- supported VisibleV8 native log output in `/work/output` and/or `/work/traces` with `.log`/`.txt` extensions;
- `/work` mount and read-only mounted Python package; a native non-root container user with the browser process-usable `/work/profile` and `/work/output`;
- `websockets==15.0.1` and `PyYAML==6.0.3`, plus the supplied entrypoint.

The launcher rejects mismatched host/daemon/image architectures and absent/different digests before navigation. **`--no-sandbox` is a documented VisibleV8 logging limitation**, not a safety feature. A disposable container with read-only base, dropped capabilities, no-new-privileges, no Docker socket, CPU/memory/pid limits and prepared job-only mounts is used. It is not a security boundary equal to native Chromium sandboxing.

A complete visibleV8 log emission/post-processing adapter must match your selected engine version; Peach will reject scans with zero trace logs and mark unsupported output rather than fabricate results. The two-loopback gateway for native lab smoke tests requires **local Docker and exact `PEACH_ALLOW_CONTAINER_LOCAL=1`**, never a remote context.

The raw grammar supported by the analyzer follows the official VisibleV8 writer: `~isolate-pointer`, `@origin:security-token`, `$script-id:parent-id-or-name:source`, `!script-id` active-script switches (not `!s`), and `g/s/c/n` host-boundary events. There is **no** upstream source hash claim. Hashes are independently calculated from recovered source bytes; source truncation, active-script unknown IDs, dynamic parent IDs and native-format unknowns stay explicit. Script IDs are scoped per isolate and trace file, and each operation retains its isolate/origin context. Current upstream raw source permits parent ID for eval but `crate/variant` concerns ad hoc ignored entire postprocessor intermediates. Comparing an engine-generated bundle requires native integration, not test assumptions.

## Compare and limits

```sh
peach compare captures/<scanner-run> captures/<firefox-run> --output reports/comparison
```

If either capture's declared engine family differs, `engine_family_mismatch` is true. Raw CDP navigation is itself an automation control method, not an erased transport fingerprint; signals include native hardware, TLS/server headers, cookie/session history, proxy/debug context, behavior, session artifacts, and blocking decisions. The project makes no “supported detectors” or immunity claim.

See [`docker/Dockerfile`](docker/Dockerfile) for a deployment recipe. Supply a verified real digest and native Linux environment before using scan. This machine has ordinary Chrome installed but lacks the required VisibleV8 image and Firefox runtime; only actual local Chrome client loopback behavior and offline/raw-native fixture validation are verified here.
