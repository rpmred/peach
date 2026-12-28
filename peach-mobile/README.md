# peach-mobile

Current Android browser baseline on `main` (GeckoView shell: opens addresses, follows links, handles back navigation; unit tests + debug APK built in GitHub CI `test.yml` `mobile` job).

## Current Status & Direction (28 December 2026)

* **The browser base is open ([ADR-0001](../docs/decisions/ADR-0001-chromium-everywhere-and-adapter-seam.md)):** DuckDuckGo, plain Chromium and Brave are being compared in issue #4, and none is chosen. This GeckoView app stays on `main` as a baseline that compiles until then.
* **Agent & contract sync ([ADR-0003](../docs/decisions/ADR-0003-owned-agent-loop-and-host-guard.md)):** `peach-code` (`messages-v2.schema.json`, `model-v2.schema.json`) and `peach-agent` (`Agent`, standalone `HostGuard`) are now consolidated on `main` with `options`/`selected`, `frames`, `batch`, `press`, `hover`, `invoke_tool`, parallel `get`, `status`/`not_sure`, and `user_action`. Mobile hosts depend on `org.peach:peach-agent` via Gradle `includeBuild` and enforce proposals through `HostGuard` on the browser boundary.
* **Project management ([docs/PM.md](../docs/PM.md)):** Track mobile tasks and handoffs via GitHub Issues (`gh issue list --repo rpmred/peach -l mod:mobile`) and merge short-lived branches to `main`.

## Build (CI / Remote Linux)

Requires Gradle 9.6, Android platform 37.2, and a real arm64 phone (or LimRun cloud Android device) for instrumented tests:

```sh
gradle -p peach-mobile testDebugUnitTest assembleDebug
gradle -p peach-mobile connectedDebugAndroidTest   # with a real phone connected
```
