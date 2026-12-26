<p align="center"><img src="src/peach/icon.png" width="160" alt="Peach"></p>

# Peach

Peach loads a page in a real browser and saves what the page did: every request, the script and response bodies, the final DOM. It then analyzes the saved capture offline. It is a measurement tool for studying bot-detection scripts on targets you are authorized to test. It does not spoof fingerprints, solve CAPTCHAs or retry a 401, 403 or 429. Those are recorded as `blocked`.

## Install

macOS (Apple Silicon and Intel) and x86_64 Linux. Chrome must already be installed.

```sh
curl -fLO https://github.com/rpmred/peach/releases/latest/download/peach && chmod +x peach
./peach --version
```

The download is a small loader. On first run it fetches Python, Tk and Peach from the same release, checks the SHA-256 and unpacks them under `~/.cache/peach/<version>`.

## Quick start

```sh
peach lab --port 8765                         # a local test page; leave it running
peach client examples/lab.yaml --thumbnail    # in another terminal
peach analyze captures/<run-id> --output reports/lab
```

`examples/lab.yaml` points at port 8765. If that port is taken, `peach lab` says so: pick another port and change `target` in the recipe to match.

`--thumbnail` floats a live view of the page above your other windows while it loads. Drag it by the strip. The three buttons close it, collapse it to the strip, and pause the picture. None of them stops the capture.

| macOS | Linux |
| --- | --- |
| <img src="docs/overlay-macos.png" width="334" alt="The overlay on macOS, buttons on the left"> | <img src="docs/overlay-linux.png" width="330" alt="The overlay on Linux, buttons on the right"> |

Collapsed:

<img src="docs/overlay-collapsed.png" width="334" alt="The overlay collapsed to its strip">

## Commands

| Command | What it does |
| --- | --- |
| `peach client RECIPE [--thumbnail]` | Visit each URL in a recipe with Chrome, or with Firefox over WebDriver BiDi |
| `peach scan URL --engine-image IMAGE --authorized` | Visit one URL with VisibleV8 Chromium in Docker and keep its native V8 trace |
| `peach analyze CAPTURE [--output DIR]` | Verify a capture's hashes, then report detector scripts, beacons and trace evidence |
| `peach compare LEFT RIGHT` | Say whether two captures came from the same browser family |
| `peach differential CLEAN HOOKED` | Compare the lab's clean page with its hooked page |
| `peach lab [--port N]` | Serve the local test pages |
| `peach doctor [--engine-image IMAGE]` | Check what `scan` needs, without starting a browser |

## Recipe

`client` takes a YAML or JSON recipe. Unknown fields are rejected.

```yaml
version: 1
authorized: true              # you attest that you may test this target
target: http://127.0.0.1:8765/
allow_hosts: [127.0.0.1]      # exact host names, no wildcards
allow_local: true             # required for loopback and private addresses
screenshot: false             # true saves page.png
output: captures
budget:
  dwell_seconds: 8            # how long the page is left to run
```

Optional fields: `visits` (up to 20 URLs, each captured separately), `engine_family: firefox` with `browser_executable`, and more `budget` limits (`command_seconds`, `max_requests`, `max_body_bytes`, `max_total_bytes`, `max_trace_bytes`). Chrome is found automatically, or set `browser_executable` or `PEACH_CHROMIUM`.

When one visit fails, the others still run. `peach` then exits 2 and lists each failure.

## What a capture holds

Each visit writes `captures/run-<id>/`:

| File | Contents |
| --- | --- |
| `manifest.json` | Target, browser, and status: `captured`, `blocked` or `failed` |
| `network.json`, `har.json` | Every request, with status and a pointer to its body |
| `bodies/` | Response bodies and POST bodies |
| `page.html`, `page.json` | Final DOM, and its title, text and links |
| `page.png` | Screenshot, when the recipe asks for one |
| `cdp-commands.json` | Every protocol command Peach sent to the browser |
| `engine.json` | Which browser ran and how it was driven |
| `capture-warnings.json` | Bodies that could not be saved, and why |
| `artifacts.json` | SHA-256 of every file above |

`analyze` refuses a capture whose files do not match `artifacts.json`, and a run whose status is `failed`.

## Limits

- Live targets need `authorized: true` and an exact host allowlist. `scan` also reads the site's `robots.txt` and stops if it disallows the URL.
- `scan` needs a VisibleV8 image that you build yourself, pinned by `@sha256:` digest, on a native linux/amd64 Docker daemon. Emulation is refused. No image is bundled, and `scan` has not been run end to end against a real image. See [`VALIDATION.md`](VALIDATION.md) and [`docker/Dockerfile`](docker/Dockerfile).
- `client` drives Chrome headless over the DevTools protocol, which a page can detect. After the dwell it reads `navigator.webdriver` with one `Runtime.evaluate`, and that command appears in `cdp-commands.json`. `scan` never sends `Runtime` or `Debugger` commands.
- Firefox captures have the DOM, and a screenshot if the recipe asks for one, but no network records.
- `--thumbnail` works with Chrome only.

## Develop

Python 3.11 or newer.

```sh
python3 -m venv .venv
.venv/bin/pip install -e '.[test]'
.venv/bin/pytest
```

Tests use loopback pages only. The ones that need Chrome or a display are skipped when there is none.

Every push to `main` builds and publishes the next version through [`release.yml`](.github/workflows/release.yml). The Apple Silicon archive is added by [`release-apple-silicon.yml`](.github/workflows/release-apple-silicon.yml), or from your own Mac:

```sh
loader/ship-apple-silicon.sh $(loader/awaiting-apple-silicon.sh)
```
