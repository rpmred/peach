# peach-agent

Shared Kotlin Multiplatform agent runtime and standalone host-side safety policy (`JVM` for Android/desktop JVM, `JS` ES modules for Chromium/extension hosts, and `macOS` native `PeachAgent.framework` for Swift).

## What Works Today

* **`peach.agent.Agent`** (`Agent.kt`) — Deterministic event-driven state machine implementing [messages-v2.schema.json](../peach-code/messages-v2.schema.json) and [model-v2.schema.json](../peach-code/model-v2.schema.json):
  * Core loop: `observe` → `askModel` → validate → `proposal` → `decision` → `receipt` → judge (`JUDGE_RULES`) → `finished` (`done` / `not_sure` / `needs_person` / `blocked` / `stopped` / `failed`).
  * **Speed & control primitives** (per [ADR-0003](../docs/decisions/ADR-0003-owned-agent-loop-and-host-guard.md)): compound `batch` proposals (1–20 steps per LLM turn), `invoke_tool` (WebMCP / host fast paths), parallel `get` (`parallel_get` + `get_result`), `press`, `hover`, combobox `options`/`selected`, §8b `status` + `user_action` follow, and `receipt.new_surface` / `surface.state == "closed"`.
* **`peach.agent.HostGuard` / `PeachGuard`** (`Guard.kt`, `PeachAgent.kt`) — Standalone host-side policy evaluator enforcing stale-observation rejection, secret-field protection, form-submit grants, origin boundaries, local-network denial, grave Account/Money/Access gating (including inside every `batch` sub-step and `invoke_tool`), and non-repetition after `outcome_unknown` sends.
* **`peach.agent.Format`** (`Format.kt`) — Shared prompt formatting, one-line untrusted-text sanitization, JSON answer parsing, `settle()` intent normalization, and `JUDGE_RULES` / `writeJudge`.
* **`peach.agent.Memory`** (`Memory.kt`) — Cross-page `PageRead` retention so comparison tasks carry previously read page text in code.
* **`peach.agent.PageContext`** (`PageContext.kt`) — Legacy v1 heading-only observation validator kept for Swift/Android smoke compatibility.

## Host Integration

* **Android / JVM:** Use Gradle `includeBuild` and depend on `org.peach:peach-agent` (see [smoke/android](smoke/android/build.gradle.kts)). Call `HostGuard` on the browser host boundary before dispatching input.
* **JS / Chrome Extension / Chromium:** Exported as `PeachAgent` and `PeachGuard` in `src/peach/extension/peach-agent.mjs`. After Kotlin edits, rebuild with `gradle extensionAgent` (JDK 17 + Gradle 8.11.1) and verify with `python3 same-build.py build/dist/js/productionLibrary ../src/peach/extension`.
* **macOS / Swift:** Import `PeachAgent.framework` (see [smoke/Consumer.swift](smoke/Consumer.swift)).

CI runs JVM unit tests (`AgentTest`, `GuardTest`, `FormatTest`, `ExamplesTest`), `same-build.py` bundle parity, Android consumer assembly, and Intel/Apple Silicon macOS framework builds on GitHub Actions (`test.yml`). Never run test suites locally on the owner's Mac (see [AGENTS.md](../AGENTS.md)).
