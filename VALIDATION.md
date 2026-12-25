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
