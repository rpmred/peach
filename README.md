<p align="center"><img src="docs/pp.webp" width="240" alt="Peach"></p>

<br>

<p align="center"><img src="docs/bw.webp" width="720" alt="Chrome, Safari, Firefox, Anthropic, Meta and OpenAI drawn as game characters"></p>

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
| `peach client RECIPE --replay CAPTURE` | Repeat a visit offline, answering every request from an earlier capture |
| `peach scan URL --engine-image IMAGE --authorized` | Visit one URL with VisibleV8 Chromium in Docker and keep its native V8 trace |
| `peach analyze CAPTURE [--output DIR]` | Verify a capture's hashes, then report detector scripts, beacons and trace evidence |
| `peach compare LEFT RIGHT` | List what differs between two captures: requests, statuses, bodies, cookies |
| `peach runs [DIR]` | List the runs in a captures directory with target, status, browser and time |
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

Optional fields: `visits` (up to 20 URLs, each captured separately), `robots: true` (read each target's `robots.txt` first and skip what it disallows), `engine_family: firefox` with `browser_executable`, and more `budget` limits (`command_seconds`, `max_requests`, `max_body_bytes`, `max_total_bytes`, `max_trace_bytes`). Chrome is found automatically, or set `browser_executable` or `PEACH_CHROMIUM`.

When one visit fails, the others still run. `peach` then exits 2 and lists each failure.

## Replay

Visit a site once, then repeat the visit as often as an experiment needs without asking the site again:

```sh
peach client recipe.yaml                                  # one live visit
peach client recipe.yaml --replay captures/<run-id>       # any number of offline ones
```

Every request is answered from the capture, redirects included. A request the capture does not hold is refused, not fetched. Cookies are not replayed, because a capture never stores their values.

## What a capture holds

Each visit writes `captures/run-<id>/`:

| File | Contents |
| --- | --- |
| `manifest.json` | Target, browser version, start and finish time, and status: `captured`, `blocked` or `failed` |
| `network.json` | Every request: status, headers, redirect hops, timing, size, and the script and line that made it |
| `har.json` | The same requests as HAR 1.2 |
| `bodies/` | Response bodies, the page as the server sent it, and POST bodies |
| `page.html`, `page.json` | Final DOM, and its title, text and links |
| `page.png` | Screenshot, when the recipe asks for one |
| `cdp-commands.json` | Every protocol command Peach sent to the browser |
| `engine.json` | Which browser ran and how it was driven |
| `capture-warnings.json` | Bodies that could not be saved, and why |
| `artifacts.json` | SHA-256 of every file above |

Cookies are recorded by name only. Their values and `Authorization` headers are never written, so a capture is safe to keep and to pass on.

`analyze` refuses a capture whose files do not match `artifacts.json`, and a run whose status is `failed`. It reports a defence as `loaded` when one of its scripts was requested, `present` when only its cookie or header was seen, and `executed` when a VisibleV8 trace shows its script running. None of these is the defence's verdict.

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

Tests use loopback pages only. The ones that need Chrome or a display are skipped when there is none. Pushing a branch runs the suite on Linux and on an Intel Mac through [`test.yml`](.github/workflows/test.yml).

Every push to `main` builds the next version, runs it on Linux and on an Intel Mac, and publishes it as the latest release through [`release.yml`](.github/workflows/release.yml). The Apple Silicon archive is published without being run first, because GitHub has not yet had a runner free for it. [`check-apple-silicon.yml`](.github/workflows/check-apple-silicon.yml) runs it when one turns up, and takes the release back to a prerelease if it fails. To run the same check on your own Apple Silicon Mac (it starts Chrome and shows the overlay for a few seconds):

```sh
loader/check-apple-silicon.sh $(loader/unchecked-apple-silicon.sh)
```
