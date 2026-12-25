# Release verification

This is a browser-measurement research foundation, not an undetectability certification or proof of success against a third-party defensive platform.

**Actually verified in this workspace during development:**
Test task environment supplies:
- native installed Google Chrome at `/Applications/Google Chrome.app/Contents/MacOS/Google Chrome`, only on authorized loopback pages, with bounded ephemeral profiles.
- raw stdlib/Python asynchronous CDP WebSockets. No Playwright, Puppeteer, Selenium, or Marionette dependency.
- actual correct script response and offline text/links extraction and requests; remote Runtime activation is forbidden in scanner allowlist.
- a synthetic VV8 raw-record fixture with script IDs, parent IDs, independently computed source hashes and safe attribution of nested functions/eval children. It is not a native VV8 Chromium build and not a production-defense result.
- authorized unsuccessful processes (bad browser executable, BiDi timeout) fail explicitly without successful measurements being emitted for a later attempted target.

**Unverified/needs operator provisioned engine:**
- a correctly pinned build revision of VisibleV8 Linux x86_64 (including C++ V8 instrumentation) with compatible log output/grammar discovered on Xvfb/openbox fonts and actual `--no-sandbox` build tradeoff;
- a real Docker daemon native architecture/image inspection, a remote actual x86_64 Linux daemon (if using Mac), and actual native log/extraction parse success;
- actual Firefox WebDriver BiDi executable command path and CLI pipeline. The fixture proves the JSON socket protocol sequence; it is not a binary Firefox browser test;
- no production third party, CAPTCHA or access-control bypass was tested or guaranteed.

Build and use supplied Dockerengine only after full image-digest and split-container security checks.
