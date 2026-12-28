# peach-agent

Shared Kotlin Multiplatform agent library and standalone host-side safety policy (`JVM` for Android/desktop JVM and `macOS` native `PeachAgent.framework` for Swift). Zero browser handles, zero committed compiled JS bundles, zero offline benchmark dumps.

## What Lives Here

* **`peach.agent.HostGuard`** (`Guard.kt`) — Standalone host-side policy engine enforcing stale-observation rejection, secret/card/OTP field protection, form-submit grants, grant expiry and allowed-action scopes, exact-origin local-network SSRF checks (`HostGuard.isNamedIn`), grave Account/Money/Access gating (including across `batch`, `press`, and `invoke_tool`), and non-repetition after `outcome_unknown` sends.
* **`peach.agent.Agent`** (`Agent.kt`) — Event-driven v2 state machine implementing [messages-v2.schema.json](../peach-code/messages-v2.schema.json) and [model-v2.schema.json](../peach-code/model-v2.schema.json) (see [ADR-0003](../docs/decisions/ADR-0003-owned-agent-loop-and-host-guard.md) for the planned refactor to typed sealed states + pluggable Local/Remote `ModelRouter`).
* **`peach.agent.Format`** (`Format.kt`) & **`peach.agent.Memory`** (`Memory.kt`) — Prompt formatting, untrusted-text sanitization, JSON answer parsing, and cross-page read memory.
* **`peach.agent.PageContext`** (`PageContext.kt`) — Legacy v1 heading-only observation validator kept for existing Swift (`smoke/Consumer.swift`) and Android (`smoke/android`) smoke consumers.

## Host Integration

* **Android / JVM:** Use Gradle `includeBuild` and depend on `org.peach:peach-agent` (see [smoke/android](smoke/android/build.gradle.kts)). Enforce every incoming proposal on the host boundary with `HostGuard`.
* **macOS / Swift:** Import `PeachAgent.framework` (see [smoke/Consumer.swift](smoke/Consumer.swift)).

CI runs JVM unit & security regression tests (`AgentTest`, `GuardTest`, `Pr7ReviewTest`, `FormatTest`, `ExamplesTest`), Android consumer assembly, and Intel/Apple Silicon macOS framework builds on GitHub Actions (`test.yml`). Never run test suites locally on the owner's Mac (see [AGENTS.md](../AGENTS.md)).
