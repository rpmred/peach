# Release verification

This is a browser-measurement research foundation, not an undetectability certification or proof of success against a third-party defensive platform.

**Actually verified in this workspace during development:**
Test task environment supplies:
- native installed Google Chrome at `/Applications/Google Chrome.app/Contents/MacOS/Google Chrome`, only on authorized loopback pages, with bounded ephemeral profiles.
- raw stdlib/Python asynchronous CDP WebSockets. No Playwright, Puppeteer, Selenium, or Marionette dependency.
- actual correct script response and offline text/links extraction and requests; remote Runtime activation is forbidden in scanner allowlist.
- a synthetic VV8 raw-record fixture with official `~` isolate, `@` origin, `$` script, `!` active-script and `g/s/c/n` operation records; parent chains, independently computed source hashes, multi-isolate attribution and origin context. It is not a native VV8 Chromium build and not a production-defense result.
- real local Chrome A/B lab run: clean `/lab/collector-clean.html` produced `tampered:false`, no tamper signals, completed Canvas/Worker fingerprint phase, and captured beacon; hooked `/lab/collector-inband-hooked.html` produced all four expected tamper signals, `fingerprintStage.executed:false`, and captured beacon. These are loopback synthetic controls, not a production bot-defense verdict.
- authorized unsuccessful processes (bad browser executable, BiDi timeout) fail explicitly without successful measurements being emitted for a later attempted target.

**Unverified/needs operator provisioned engine:**
- a correctly pinned build revision of VisibleV8 Linux x86_64 (including C++ V8 instrumentation) with compatible log output/grammar discovered on Xvfb/openbox fonts and actual `--no-sandbox` build tradeoff;
- a real Docker daemon native architecture/image inspection, a remote actual x86_64 Linux daemon (if using Mac), and actual native log/extraction parse success;
- actual Firefox WebDriver BiDi executable command path and CLI pipeline. The fixture proves the JSON socket protocol sequence; it is not a binary Firefox browser test;
- no production third party, CAPTCHA or access-control bypass was tested or guaranteed.

Build and use supplied Dockerengine only after full image-digest and split-container security checks.

## Companion acceptance checks

The table describes repeatable checks in the branch workflow. Use the CI result for the commit being shipped. The recorder and the companion have different observation scopes.

| Capability | Acceptance check | Coverage boundary |
| --- | --- | --- |
| Chromium integration | Real loopback visit, redirects, process teardown | Installed Chrome on Linux and Intel macOS |
| Script collection | Compare the lab script's stored digest with its report entry | Available response bodies |
| Script identification | Ignore images, partial responses, errors, lookalikes and query-only matches | Heuristic product identification |
| Behavioral analysis | Attribute the lab API call to its initiating script and count per-script trace operations | Live CDP network events and VV8 fixtures |
| Malicious script classification | Verify a listed digest, suspicious indicators and unknown scripts separately | User-supplied list and review flags |
| Persistent script intelligence | Reopen history, check repeated sightings and clear it | Local digests, counts and dates |
| Active tab integration | Load the extension, review the lab page and select a heading | A test-only loopback permission simulates the toolbar grant |
| Background browsing | Read a loopback page through a fresh browser, refuse redirects and handle 429 | Static page preview |
| Consumer interface | Load the panel document and check its outline and script list in Chrome for Testing | Unpacked build, no store publication |
| User takeover and coordination | Stop a job, disconnect its port, reject concurrent reads and hand control back | A fresh user visit does not transfer browser state |

The extension test uses a disposable extension copy and opens its panel document as a Chrome extension tab. It exercises the real browser and native messaging channel. It does not automate the toolbar gesture or test Chrome Web Store installation. The isolated reader test substitutes an approved loopback destination for the public address check. No real third-party site is used as a test target.

## Browser observations

The dedicated Chrome for Testing job validates live and preview observations, scrolls an offscreen heading, rejects an identical replacement node, clears history while a review is pending and checks same-document navigation. A separate window activation and a blocked queue result are injected into the panel handlers. The real reader receives 401, 403 and 429 headers with unfinished bodies on loopback.

The Kotlin JVM and Chrome checks use the same decision examples in `peach-code`. The Android check assembles a debug APK. It does not run the app on a phone. The Intel Mac executes a Swift consumer and builds a second framework for Apple Silicon. The mobile agent library is source-only in this desktop release.
