# peach-agent

Shared Kotlin Multiplatform v2.1 agent core and standalone host-side safety policy (`JVM` for Android/desktop JVM and `macOS` native `PeachAgent.framework` for Swift). Zero browser handles, zero committed compiled JS bundles, zero offline benchmark dumps.

## Frozen Public Contract & Agent R&D Proof

- See [API_CONTRACT.md](API_CONTRACT.md) for the exact frozen Kotlin + Swift (`PeachAgent.framework`) public surface used by Stage 2 hosts (`peach-desktop`, `peach-mobile`).
- See [AGENT_RD.md](AGENT_RD.md) for the 7 empirical failure modes, architectural invariants, and live `Qwen3VL-4B` before/after A/B benchmark results.

## Architecture (All Core Files `< 350 LOC`)

* **`PeachHostBridge`** (`HostBridge.kt`) — Idiomatic Kotlin/Android & Swift facade integrating `AgentEngine`, `HostGuard`, `ModelRouter`, and checkpoint persistence without hand-assembled JSON.
* **`HostGuard` & `GuardRules`** (`Guard.kt`, `GuardRules.kt`) — Standalone single-source host-boundary policy engine enforcing stale observations, secret/card/OTP denial, form-submit grants, grant expiry/scopes, exact-origin `HostGuard.isNamedIn`, grave Account/Money/Access gating, and unclear-send non-repetition.
* **`AgentEngine`, `ActionPlanner`, `ExecutionTransitions`, `AgentGates`** (`AgentEngine.kt`, `ActionPlanner.kt`, `ExecutionTransitions.kt`, `AgentGates.kt`) — Explicit sealed FSM (`Idle`..`Finished`) with `AgentCheckpoint` persistence, pre-ask overlay/parrot gate, pre-finish completeness & number-grounding gate, and strict judge verdict validation.
* **`PromptBuilder`, `ObservationDiff`, `WorkingMemory`, `MemoryExtractor`** — Capability-filtered rules & JSON Schema, KV-cache prefix-stable multi-turn messages with `<untrusted_page>` sandwich, partitioned long-page budgeting, provenanced `(sourceUrl, key)` facts, hub-candidate coverage, and 2-cycle oscillation detection.
* **`ModelRouter` & `RemoteCodecs`** (`ModelRouter.kt`, `RemoteCodecs.kt`) — Pluggable `Local` (LiteRT-LM / llama.cpp), `Remote` (OpenAI-compatible / Gemini / Anthropic with fail-closed `RemoteEgressConsent`), and `Hybrid` sticky-escalation router.
* **`Protocol` & `ProtocolCodec`** (`Protocol.kt`, `ProtocolCodec.kt`) — Typed `@Serializable` v2 wire & model-adapter models matching `peach-code/messages-v2.schema.json` and `model-v2.schema.json`.
* **`PageContext`** (`PageContext.kt`) & **`Agent`** (`Agent.kt`) — Legacy backward-compatible entrypoints.

## Local Apple Silicon Verification

Run Kotlin JVM tests, macOS ARM64 native tests, framework linking, and Swift consumer smoke directly on Apple Silicon (never launch Chrome, overlay, or `pytest` locally — see [AGENTS.md](../AGENTS.md)):

```bash
gradle -p peach-agent jvmTest macosArm64Test linkDebugFrameworkMacosArm64 --no-daemon
frameworks="$PWD/peach-agent/build/bin/macosArm64/debugFramework"
swiftc -F "$frameworks" -framework PeachAgent -Xlinker -rpath -Xlinker "$frameworks" \
  peach-agent/smoke/Consumer.swift -o peach-agent/build/consumer && peach-agent/build/consumer
```
