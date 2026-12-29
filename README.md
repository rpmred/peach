<p align="center"><img src="docs/pp.webp" width="240" alt="Peach"></p>

<br>

<p align="center"><img src="docs/bw.webp" width="720" alt="Chrome, Safari, Firefox, Anthropic, Meta and OpenAI drawn as game characters"></p>

# Peach

We chose [plain Chromium for Peach on Mac](docs/decisions/ADR-0004-chromium-mac.md). The downloads below are for the existing tools. The browser build is still in development.

Peach has a Chrome companion for reading alongside a user and a separate research recorder for authorized browser measurements. The companion can outline a tab, flag scripts for review and read public pages in a separate browser. The recorder saves network traffic and page content for offline analysis. Peach leaves access checks and CAPTCHAs to the person browsing. Whether a site can distinguish agent actions from manual input remains unverified.

## Repository layout (by responsibility)

| Module | Responsibility |
| --- | --- |
| [peach-code](peach-code/README.md) | Single contract source of truth: v2.1 host/agent/model schemas, spec, examples, and contract tests |
| [peach-agent](peach-agent/README.md) | Shared Kotlin Multiplatform agent library & standalone `HostGuard` (`JVM` + `macOS` native `PeachAgent.framework`) |
| [peach-desktop](peach-desktop/README.md) | Desktop browser host & unpacked Chrome Companion extension (`extension/`) |
| [peach-mobile](peach-mobile/README.md) | Mobile browser host boundary (Android & iOS) behind the `peach-code` adapter seam |
| [peach-scan](peach-scan/README.md) | Authorized browser measurement, VisibleV8 scanner, replay, overlay, loopback lab, Docker & `peach` CLI |
| [peach-release](peach-release/README.md) | Self-updating stage1/stage2 release loader, platform archive builder & Apple Silicon verification |

The desktop release runs independently. See [docs/PM.md](docs/PM.md) and [docs/decisions/](docs/decisions/README.md) for active architecture decisions.

## Install

macOS (Apple Silicon and Intel) and x86_64 Linux. Chrome must already be installed.

```sh
curl -fLO https://github.com/rpmred/peach/releases/latest/download/peach && chmod +x peach
./peach --version
```

The download is a small loader. On first run it fetches Python, Tk and Peach from the same release, checks the SHA-256 and unpacks them under `~/.cache/peach/<version>`.

## Connect the companion

1. Run `./peach companion`. Copy the folder printed under `load_unpacked`.
2. In Google Chrome, open `chrome://extensions`, enable Developer mode, click **Load unpacked** and select that folder. Copy the ID shown for Peach Companion.
3. Run `./peach companion EXTENSION_ID` with that ID. It registers a local Native Messaging host for this extension only. Open the Peach toolbar icon on an ordinary web page and choose **Review this tab**.

The extension is distributed unpacked. Repeat setup after changing installation paths or versions. The host needs the installed Python environment or the release cache to remain available. No server listens on a port for companion commands.

**This tab** shows up to 24 clickable headings. Click a heading to scroll to it. A review inspects up to 128 script elements in the top document. It hashes up to 1 MiB of eligible inline JavaScript in the tab where Web Crypto is available. The host gets digests, static indicators and external script addresses stripped of credentials, query and fragment. External references do not establish loading, execution or content. Review is a snapshot. Click the toolbar icon again after switching to a new site.

**Read alongside** accepts up to five explicitly entered public HTTPS addresses, one at a time. Use only pages you are authorized to read. A disposable Chrome profile requests each page without your login. The reader disables JavaScript, denies downloads and refuses redirects and subresources through its page connection. Pages that require scripts may be incomplete. A 401, 403 or 429 ends the queue. **Pause queue** lets the current page finish. **Stop all** cancels it and clears the queue. **Open in my browser** starts a fresh visit in your normal Chrome session. The last five results stay in the panel until you close it.

**Local history** is off by default. When enabled it retains up to 10,000 digests with observation counts and dates. Entries unseen for 30 days are removed on the next history update. **Clear history** clears the companion database. You can place a trusted SHA-256 list in `malicious.sha256` in the data directory printed at setup. Peach includes no reputation feed. Remove the extension in Chrome and the registered JSON file shown at setup to disconnect. The data directory is separate.

## Research quick start

```sh
peach lab --port 8765                         # a local test page; leave it running
peach client peach-scan/examples/lab.yaml --thumbnail    # in another terminal
peach analyze captures/<run-id> --output reports/lab
```

`peach-scan/examples/lab.yaml` points at port 8765. If that port is taken, `peach lab` says so: pick another port and change `target` in the recipe to match.

`--thumbnail` floats a live view of the page above your other windows while it loads. Drag it by the strip. The three buttons close it, collapse it to the strip, and pause the picture. None of them stops the capture.

| macOS | Linux |
| --- | --- |
| <img src="docs/overlay-macos.png" width="334" alt="The overlay on macOS, buttons on the left"> | <img src="docs/overlay-linux.png" width="330" alt="The overlay on Linux, buttons on the right"> |

Collapsed:

<img src="docs/overlay-collapsed.png" width="334" alt="The overlay collapsed to its strip">

## Commands

| Command | What it does |
| --- | --- |
| `peach companion [EXTENSION_ID]` | Locate the unpacked Chrome panel or register its local host |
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
screenshot: false             # off by default, true saves page.png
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

**Treat research captures and reports as sensitive.** Peach removes cookie values and redacts Authorization and Proxy-Authorization in header records. URLs, other headers, form submissions, response bodies, page content and optional screenshots can still expose credentials or personal information. Review them before sharing. Delete captures and reports when you no longer need them.

## Script evidence

```sh
peach analyze captures/<run-id> --output reports/lab
# Optional, with your own trusted whitespace-separated list of SHA-256 digests
peach analyze captures/<run-id> --history ~/.local/share/peach --denylist known.sha256
```

Analysis verifies the capture inventory and rejects failed runs. Keep reports and history outside the capture. Each analysis with history enabled counts a digest once, even if several scripts share it. The example uses the same history directory as the companion.

- **Loaded** requires a successful script response. **Present** reports cookie or header evidence. **Executed** requires native operations attributed to a matching script. A product name alone says nothing about whether the script is harmful or whether the site accepted the visit.
- The JSON `scripts` array separates response fingerprints and browser-reported network initiators from engine observations. Repeated URLs leave attribution ambiguous. Fallback bodies and incomplete trace sources do not get definitive fingerprints.
- **Known-malicious** requires an exact match on your trusted list. **Review** flags static clues such as instruction-like text or combinations of input and networking references. Ordinary apps can trigger these heuristics. **Unknown** makes no safety claim.
- A main document response with HTTP 401, 403 or 429 marks the visit blocked. Subresource errors stay in the network evidence. Older captures without frame labels cannot establish this outcome in offline analysis.

## Scan a live site

`scan` runs the page in VisibleV8 Chromium, which logs every property a script reads from inside the engine, with no script injected into the page. `analyze` then lists each script that read a property only automation has (`navigator.webdriver`, `callPhantom`, `$cdc_…`, `__playwright…`), and names its product where it can.

```sh
peach scan https://www.example.com/ --engine-image IMAGE@sha256:… --authorized \
    --allow-host www.example.com --dwell-seconds 15 --max-requests 500
peach analyze captures/<run-id> --output reports/example
```

A script is named by its address; or by the product cookie that a POST to the script's own address is answered with, which is how a sensor served from an unguessable first-party path is recognised; or by text that only that product's script carries. A script that matches none of these is reported unnamed, with its address and what it read. Asking the page's root element for a Selenium attribute counts as looking, the same as reading a property.

Two weaker kinds of evidence are reported apart from those. A script that names automation tools in its source (`HeadlessChrome`, `PhantomJS`, `webdriver`) but was not seen looking is listed as `mentions`: that is how a test of the user agent shows up, since the engine does not log a pattern run over a string. And a flag the server wrote into the page, such as `"isBot":false`, is reported with its value. It is the one verdict a capture can show, and it may come from a cached page. Products that look for automation on behalf of advertisers are marked `ad traffic verification`, a site's own code is marked `the site's own`, and the rest are `access defence`.

`scan` cannot run on an Apple Silicon Mac. [`scan-sites.yml`](.github/workflows/scan-sites.yml) runs it on GitHub's Linux runner for the addresses you give it, and keeps the captures for a day:

```sh
gh workflow run scan-sites.yml -f sites="https://www.example.com/ https://www.example.org/"
```

Each site is loaded once. A site whose `robots.txt` disallows the address is not visited. If a site does not answer the request for `robots.txt`, the engine's own browser asks for it, from a profile of its own.

## Limits

- Live targets need `authorized: true` and an exact host allowlist. `scan` also reads the site's `robots.txt` and stops if it disallows the URL.
- `scan` needs a VisibleV8 image pinned by `@sha256:` digest on a native linux/amd64 Docker daemon. Emulation is refused. No image is bundled: build [`peach-scan/docker/Dockerfile`](peach-scan/docker/Dockerfile) on a base the VisibleV8 project publishes, as [`test.yml`](.github/workflows/test.yml) does. Every release is scanned this way against the lab before it is published.
- A script that reads an automation-only property is looking for automation. What it concluded, and what the site did about it, is not in a capture.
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

Pushes to `main` run CI without publishing. To publish an approved release of the existing tools, manually run [`release.yml`](.github/workflows/release.yml) on `main`. The workflow builds the next version and checks it on Linux and an Intel Mac before publication. Before publishing, the Intel Mac verifies the Apple Silicon archive against the loader's checksum, checks the required files and uses `lipo` to verify the ARM64 architecture of the interpreter and native libraries.

After publication, [the native check](.github/workflows/check-apple-silicon.yml) runs the released loader and Chrome on an Apple Silicon Mac. If GitHub cancels the job before assigning a machine, the workflow retries up to four times, alternating between macOS 15 and 26. A newer commit on main stops retries for the older check. Only a successful native run adds “Checked on Apple Silicon” to release notes. If no runner becomes available, verification stays pending. Two failed native smoke attempts demote the release to a prerelease. A missing browser or failed asset download does not.

To run the same check on your own Apple Silicon Mac (it starts Chrome and shows the overlay for a few seconds):

```sh
peach-release/check-apple-silicon.sh $(peach-release/unchecked-apple-silicon.sh)
```

Or have the Mac check each new release by itself. Every ten minutes it asks GitHub for an unchecked release, and runs the check only if nobody has touched the Mac for ten minutes. Nothing appears on screen: Chrome is headless and the overlay is not opened, which the release notes say. It is not a GitHub runner, so pull requests cannot reach it. `uninstall` removes it.

```sh
peach-release/idle-check.sh install
```
