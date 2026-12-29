# `peach-agent` Frozen Public API Contract (v2.1)

This document freezes the Kotlin/JVM (Android) and Swift (`PeachAgent.framework` via Kotlin/Native) public surface of `peach-agent` for Stage 2 host integration (`peach-desktop` macOS Swift/WKWebView and `peach-mobile` Android WebView/LiteRT-LM).

## 1. Module Entrypoints & Package

- **Package:** `peach.agent` (Gradle artifact `org.peach:peach-agent`, Apple framework `PeachAgent.framework`).
- **Primary Host Facade:** `PeachHostBridge` (`HostBridge.kt`) — zero raw JSON string assembly required on either Kotlin or Swift hosts.
- **Standalone Host-Boundary Guard:** `HostGuard` (`Guard.kt`) + `GuardDecision` — enforced strictly on the host side before executing any browser action.
- **Core State Machine & Memory:** `AgentEngine` (`AgentEngine.kt`), `AgentState` / `AgentPhase` / `AgentCheckpoint` (`State.kt`), `WorkingMemory` (`WorkingMemory.kt`).
- **Model Routing & Prompting:** `ModelRouter` / `LocalModelAdapter` / `RemoteModelTransport` / `RemoteModelBackend` / `RemoteEgressConsent` (`ModelRouter.kt`, `RemoteCodecs.kt`), `PromptBuilder` (`PromptBuilder.kt`), `ObservationDiff` (`ObservationDiff.kt`).
- **Backward Compatibility:** `Agent` (`Agent.kt`) wraps `AgentEngine(..., AgentConfig.LEGACY_COMPAT)`; `PageContext` (`PageContext.kt`) remains untouched for v1 heading smoke tests.

## 2. `PeachHostBridge` (Recommended Host Integration Surface)

| Kotlin Signature | Swift (`PeachAgent.framework`) Signature | Purpose |
|---|---|---|
| `PeachHostBridge(limit: Int = 6000, modelLooks: Boolean = false)` | `PeachHostBridge(limit: 6000, modelLooks: false)` / `PeachHostBridge()` | Creates engine (`AgentConfig.DEFAULT`) + standalone `HostGuard`. |
| `val state: AgentState` / `val phase: AgentPhase` | `bridge.state` / `bridge.phase` | Current sealed FSM state (`Idle`, `Observing`, `Deciding`, `AwaitingApproval`, `AwaitingPresence`, `AwaitingPerson`, `Executing`, `Verifying`, `Finished`) and flat Swift-switchable `AgentPhase`. |
| `configureHost(capabilities: HostCapabilities)` | `bridge.configureHost(capabilities:)` | Declares host capabilities (`hello`). |
| `applyGrant(grant: GrantMessage)` / `clearGrant()` | `bridge.applyGrant(grant:)` / `bridge.clearGrant()` | Installs/clears active task grant for both `AgentEngine` and `HostGuard`. |
| `startTask(id, text, surface, maxSteps, maxMinutes): List<BridgeOutput>` | `bridge.startTask(id:text:surface:maxSteps:maxMinutes:)` | Resets `HostGuard` and starts one task; emits `observe`, `open`, or `ask`. |
| `submitObservation(observation: ObservationMessage): List<BridgeOutput>` | `bridge.submitObservation(observation:)` | Updates host's current observation for `HostGuard` and advances `AgentEngine`. |
| `currentModelRequest(): ModelRequest?` | `bridge.currentModelRequest()` | Returns multi-turn KV-cache-friendly `ModelRequest` (`cacheable` system + task prefix, compact delta, `structuredOutputJsonSchema`, `actionSchemas`). |
| `stepModel(router: ModelRouter): List<BridgeOutput>` | `bridge.stepModel(router:)` | Runs `ModelRouter` on `currentModelRequest()` and feeds result into `AgentEngine`. |
| `submitModelAnswer(observationId: String, text: String): List<BridgeOutput>` | `bridge.submitModelAnswer(observationId:text:)` | Feeds raw model output directly if host manages inference externally. |
| `guardProposal(proposal, searchRefs, allowLocalNetwork): GuardDecision` | `bridge.guardProposal(proposal:searchRefs:allowLocalNetwork:)` | Evaluates proposal on host boundary before executing browser input. |
| `guardAddress(url: String, allowLocalNetwork: Boolean): GuardDecision` | `bridge.guardAddress(url:allowLocalNetwork:)` | Checks `open`/`get` URL against `http(s)` & local-network SSRF rules. |
| `isLocalOriginNamedIn(url: String): Boolean` | `bridge.isLocalOriginNamedIn(url:)` | Exact normalized `scheme://host:port` check against user's task & replies (`HostGuard.isNamedIn`). |
| `submitDecision(proposalId: String, decision: String): List<BridgeOutput>` | `bridge.submitDecision(proposalId:decision:)` | Delivers host guard decision (`ready`, `stale`, `unavailable`, `denied`, `needs_approval`, `needs_presence`). |
| `submitReceipt(proposal: ProposalMessage?, receipt: ReceiptMessage): List<BridgeOutput>` | `bridge.submitReceipt(proposal:receipt:)` | Records receipt in both `HostGuard` (locking repeats after `outcome_unknown`) and `AgentEngine`. |
| `submitReply(questionId, answer, text)` / `submitControl(surface, holder, reason)` / `submitHandoff(surface, to, result)` / `submitUserAction(event)` / `submitGetResult(result)` / `submitSurfaceClosed(surface)` / `stopTask(taskId, reason)` | Same camelCase Swift labels | Delivers remaining v2 host lifecycle events cleanly without raw JSON. |
| `encodeCheckpoint(): String` / `restoreCheckpoint(checkpointJson: String): Boolean` | `bridge.encodeCheckpoint()` / `bridge.restoreCheckpoint(checkpointJson:)` | Versioned (`version: 1`) full state + `WorkingMemory` + `RouterState` persistence across background app kills. |
| `onEventJson(json: String): List<String>` | `bridge.onEventJson(json:)` | Raw v2 JSON transport entrypoint for IPC/pipe hosts. |

### Swift-Friendly Companion Factories (`PeachHostBridge.companion`)
- `element(ref, role, name, enabled, submits, secret, filled, group): ElementItem`
- `textItem(ref, role, text): TextItem`
- `observation(id, surface, url, title, load, barrierKind, text, elements, complete): ObservationMessage`
- `grant(id, task, origins, allows, account, expires, spendMax, spendCurrency): GrantMessage`
- `receipt(proposalId, result, effect): ReceiptMessage`
- `clickProposal(id, observationId, ref): ProposalMessage` / `typeProposal(id, observationId, ref, text): ProposalMessage`
- `isOriginNamedIn(url, written): Boolean`

## 3. Standalone `HostGuard` Surface (Host Boundary SSOT)

Hosts MUST pass every incoming proposal through `HostGuard` (directly or via `PeachHostBridge.guardProposal`) before injecting any click, keystroke, navigation, batch, or tool call:

- `HostGuard(nowInMilliseconds: () -> Long = ...)`
- `evaluate(proposal: ProposalMessage, observation: ObservationMessage?, supportedActions: Set<String>, grant: GrantMessage? = null, searchRefs: Set<String> = emptySet(), allowLocalNetwork: Boolean = false): GuardDecision`
- `evaluate(proposal: JsonObject, ...)` & `evaluateJson(proposalJson: String, ...): String` (fail-closed on malformed non-null `grant` / `grantJson`)
- `recordReceipt(...)`, `recordUserAction(...)`, `recordApproval(...)`, `address(url, allowLocalNetwork)`, `reset()`
- `HostGuard.isNamedIn(url: String, written: String): Boolean` — exact-origin token matching (prevents port-8080 vs port-80 substring and `localhost` prose SSRF bypasses).

## 4. `ModelRouter` & Egress Consent Contract

- **Local Adapter:** Implement `LocalModelAdapter` (`modelName`, `supportsVision`, `isAvailable()`, `complete(request: ModelRequest): String`) for LiteRT-LM (Android) or llama.cpp/MLX (macOS) and wrap in `LocalModelBackend`.
- **Remote Transport:** Implement `RemoteModelTransport` (`postJson(endpointUrl, headers, bodyJson): String`) with OkHttp (Android) or `URLSession` (macOS) and wrap in `RemoteModelBackend(RemoteBackendConfig, RemoteEgressConsent, transport)`. Supports `RemoteProvider.OPENAI_COMPATIBLE`, `GEMINI`, and `ANTHROPIC` (with `cache_control: {"type": "ephemeral"}` on `cacheable` messages).
- **Zero Unauthorized Egress:** Both `ModelRouter` and `RemoteModelBackend` enforce `RemoteEgressConsent.permits(pageOrigin, hasAccount)` — failing closed when `granted == false`, `consentId` is blank, `hasAccount && !allowAccountPages`, or `allowedOrigins` is non-empty and `pageOrigin` is blank/unmatched.
- **Hybrid Escalation:** `RoutingPolicy.Hybrid` runs local-first and escalates via serializable `RouterState` on judge verification, invalid outputs, 2-cycle oscillation (sticky 3 turns), post-denial/injection (sticky 2 turns), and post-judge refusal (sticky rest of task).

## 5. Required Host Invariants for Stage 2 (`desktop-macos` & `mobile-android`)

1. **Always enforce `HostGuard`** before dispatching browser input; treat `needs_presence` as mandatory biometric/device-lock confirmation and `denied`/`stale` as non-executing.
2. **Pause task time limit** while `bridge.phase == AWAITING_PERSON`, `AWAITING_APPROVAL`, or `AWAITING_PRESENCE`.
3. **Emit `outcome_unknown`** when a surface closes or navigates mid-action before completion can be verified.
4. **Occluded overlay text:** In host DOM extraction (`page.js`), avoid surfacing text occluded behind `position: fixed` / `<dialog>` modals as plain clickable page content alongside `"Accept"` buttons.
5. **Persist `encodeCheckpoint()`** on background/lifecycle pause, restore via `restoreCheckpoint(...)` on resume, and re-apply any active `GrantMessage` via `applyGrant(...)` (grants carry host-managed expiry/scope outside the checkpoint).
