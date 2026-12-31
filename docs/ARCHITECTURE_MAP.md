# Peach Architecture Map & Review Rubric

> **Purpose:** Single source of truth for Peach's **middle-out Chromium architecture** across macOS, Windows, Android, and iOS. Use this document to onboard contributors and to **audit/review any PR or implementation** against hard Pass/Fail architectural invariants.

---

## 1. System Architecture (Middle-Out)

Chromium (Blink + `chrome/browser/glic/` + `chrome/browser/actor/` + `components/skills/` + `chrome/browser/ai/`) is the **single shared browser core** on all platforms (Windows, macOS, Linux, Android, and entitled Blink on iOS).

```mermaid
flowchart TB
    subgraph Panel["peach-panel/ (ONE Shared Guest Web App — --glic-guest-url)"]
        App["app/\nChat · Approvals · Model Picker · Settings · History · /Skills"]
        Bridge["glic-bridge/\nTyped wrapper over Chromium glic_api.ts"]
    end

    subgraph Core["peach-core/ (Chromium Core + Local Service Mesh)"]
        Glic["glic-host/\nDesktop Side Panel · Android BottomSheet · iOS Sheet\nZero Google-account gating"]
        APC["actor-adapter/\nAnnotatedPageContent -> ObservationMessage\nProposalMessage -> actor::ToolRequest (25+ native tools)"]
        DomAI["dom-ai-bridge/\nRewires chrome/browser/ai/ -> Model Mesh\nwindow.LanguageModel + navigator.modelContext (WebMCP)"]
        Mesh["service-mesh/\nHostGuard · ModelRouter · RemoteEgressConsent\nLocal Runtimes · SKILL.md Gate · AgentCheckpoint"]
    end

    subgraph Brain["peach-agent/ (Frozen KMP v2.1 Brain — Single Package)"]
        Engine["AgentEngine · WorkingMemory · PromptBuilder\nAgentGates · ObservationDiff · HostSession"]
    end

    subgraph Shells["Thin OS Packaging & Native Bridges Only"]
        Mac["peach-desktop/chromium-mac/\nTouch ID · MLX/llama.cpp · Chrome skill import"]
        Win["peach-desktop/chromium-win/\nWindows Hello · DirectML/Vulkan · Chrome skill import"]
        And["peach-mobile/chromium-android/\nBiometricGate · ForegroundService · LiteRT-LM"]
        IOS["peach-mobile/chromium-ios/\nEntitled Blink (use_icf=false) · XPC Exts · Face ID · MLX"]
    end

    App <--> Bridge
    Bridge <-->|"glic_api.ts (Mojo)"| Glic
    Glic <--> Engine
    APC <-->|"peach-code/ v2 schemas"| Engine
    Engine <--> Mesh
    Mesh <-->|"HostGuard-approved only"| APC
    DomAI <--> Mesh
    Shells --> Core
```

---

## 2. Repository Directory Map & Ownership

| Path | Role | Owns | Strictly Forbidden Here |
|---|---|---|---|
| [`peach-core/chromium/`](../peach-core/chromium/README.md) | Engine build & patches | Per-OS `args.gn`, minimal patch queue (`source_updates.gni` style), Chromium milestone pin. | UI screens, agent prompts, forked copies of upstream Chromium files when a GN override works. |
| [`peach-core/glic-host/`](../peach-core/glic-host/README.md) | Native panel/sheet host | `enable_glic = true`, `--glic-guest-url` wiring, Google-account gating removal, `SkillsService` (`SKILL.md`) wiring. | Chat UI rendering, LLM HTTP calls, proprietary Google endpoints. |
| [`peach-core/actor-adapter/`](../peach-core/actor-adapter/README.md) | Observe & actuate seam | `AnnotatedPageContent` → `ObservationMessage`; `ProposalMessage` → `actor::ToolRequest` (Click, Type, `AttemptFormFillingTool`, `LoadAndExtractContentTool`, WebMCP `ScriptTool`, `ObservationDelayController`). | Custom JS DOM scrapers (`page.js`), synthetic JS clicks, bypassing `HostGuard`. |
| [`peach-core/dom-ai-bridge/`](../peach-core/dom-ai-bridge/README.md) | Website DOM AI bridge | Rewiring `chrome/browser/ai/` (`AIManagerKeyedService`, Electron `registerLocalAIHandler` pattern) so `window.LanguageModel` & `navigator.modelContext` hit Peach's Model Mesh. | Exposing private user `chrome://skills` or cookies to untrusted web pages. |
| [`peach-core/service-mesh/`](../peach-core/service-mesh/README.md) | Local control/runtime plane | `HostGuard` policy boundary, `ModelRouter` + `RemoteEgressConsent`, local runtime adapters, `SKILL.md` validator/importer, durable `AgentCheckpoint` store. | Direct browser DOM manipulation, UI layout code, unconsented cloud egress. |
| [`peach-agent/`](../peach-agent/README.md) | Canonical KMP agent brain | `AgentEngine`, `WorkingMemory`, `PromptBuilder`, `AgentGates`, `ObservationDiff`, `HostGuard`, `ModelRouter`, shared `HostSession`. Must preserve all 7 v2.1 R&D invariants (`AGENT_RD.md`). | Platform UI, WebView/WKWebView code, files > 350 LOC in `commonMain`, unbenchmarked prompt tweaks. |
| [`peach-code/`](../peach-code/README.md) | Contract SSOT | `messages-v2.schema.json`, `model-v2.schema.json`, examples, protocol spec. | Platform-specific hacks or undocumented schema drift. |
| [`peach-panel/`](../peach-panel/README.md) | **ONE** shared agent UI | Single web app loaded in Glic across all 4 OSes: chat, streaming markdown, approval/tool cards, model picker, settings, history, `/` skills. | Native SwiftUI/Compose/Win32 chat UIs, direct DOM scraping, bypassing `glic_api.ts`. |
| [`peach-desktop/chromium-mac/`](../peach-desktop/chromium-mac/README.md) | macOS shell & OS bridge | `.app` packaging/signing, Touch ID (`LAContext`), MLX/`llama.cpp` binding, Chrome desktop skill importer. | `WKWebView`, custom chat UI, duplicate agent loop. |
| [`peach-desktop/chromium-win/`](../peach-desktop/chromium-win/README.md) | Windows shell & OS bridge | Installer/packaging, Windows Hello, DirectML/Vulkan model binding, Chrome desktop skill importer. | WebView2 black-box runtime, custom chat UI, duplicate agent loop. |
| [`peach-mobile/chromium-android/`](../peach-mobile/chromium-android/README.md) | Android shell & OS bridge | Chromium APK (`enable_glic = true`, `is_desktop_android = true`), Android `BottomSheet` mount, `LiteRtLmAdapter`, `BiometricGate`, `AgentForegroundService`. | System `android.webkit.WebView`, `peach_page.js`, duplicate Compose chat UI. |
| [`peach-mobile/chromium-ios/`](../peach-mobile/chromium-ios/README.md) | iOS shell & OS bridge | Entitled Chromium/Blink (`use_icf = false`), BrowserEngineKit XPC extensions (`WebContent`/`Rendering`/`Networking`), SwiftUI sheet mounting Glic `WebContents`, Face ID (`LAContext`), MLX/`llama.cpp`. | `WKWebView` fallback in entitled builds, linking `use_icf = true`, porting unrelated UI veneers. |
| [`peach-scan/`](../peach-scan/README.md) | Offline CI/lab verification | Anti-detection, VisibleV8/paired human-vs-agent telemetry benchmarks. | Shipping scan code in user browsers, running Chrome/pytest locally on the owner's Mac. |

### Legacy / Archived Folders (Do Not Extend)
- `peach-desktop/macos/` (`WKWebViewSurface.swift`) — Paused per ADR-0004; reference only.
- `peach-desktop/extension/` — Obsolete once Chromium owns Glic + Actor; do not add features.
- `peach-mobile/android/` (`WebViewSurface.kt`, `peach_page.js`) — Salvage `BiometricGate.kt` and `AgentForegroundService.kt` into `chromium-android/`, then archive.

---

## 3. Code & Architecture Review Rubric (Pass / Fail)

When reviewing a PR, branch, or milestone, score every applicable gate below. **Any single FAIL blocks merge.**

### A. `peach-core` Gates
- [ ] **Zero Google-account dependency:** Glic, Actor, Skills, and `window.LanguageModel` work completely offline / without signing into a Google account or hitting Google's Gemini endpoints.
- [ ] **No custom DOM scraper:** Observations come from Chromium `AnnotatedPageContent` (`ai_page_content.mojom`), not injected JS (`page.js` / `observation.js`).
- [ ] **Native Actor execution:** Click, type, select, scroll, autofill (`AttemptFormFillingTool`), background extraction (`LoadAndExtractContentTool`), and WebMCP (`ScriptTool`) dispatch through `chrome/browser/actor/tools/`—no synthetic JS click/input shims.
- [ ] **Single `HostGuard` choke point:** Every `actor::ToolRequest` (including form fills, file uploads, and navigations) passes through `HostGuard` on the host boundary before execution. Fail-closed on malformed grants, blank origins, or local-network SSRF.
- [ ] **Minimal upstream diff:** Chromium customizations use GN build flags and isolated Peach files rather than sprawling edits across upstream Chromium files.
- [ ] **DOM AI isolation:** `window.LanguageModel` routes to the Model Mesh without leaking user `chrome://skills`, cookies, or cross-origin page content to web pages.

### B. `peach-agent` Gates
- [ ] **Single canonical package:** Zero forked copies of `AgentEngine`, `HostGuard`, or `HostSession` in platform directories.
- [ ] **All 7 v2.1 R&D invariants preserved:** Any change to prompts, FSM, memory, or gates must pass head-to-head live-LLM A/B benchmarks with zero regressions vs. `AGENT_RD.md` baseline (Track A `91.7%` TSR / `0.0%` false answers / `0` safety escapes).
- [ ] **File hygiene:** Every `commonMain` source file in `peach-agent` is `< 350 LOC`, deterministic on JVM + macOS Native, and free of global mutable state.
- [ ] **Fail-closed egress:** `ModelRouter` and `RemoteModelBackend` block all cloud calls unless `RemoteEgressConsent` is explicitly granted for that origin/account state.

### C. `peach-panel` Gates
- [ ] **One UI everywhere:** No duplicate native chat/model-picker/settings screens built in SwiftUI, Compose, or Win32.
- [ ] **Strict `glic_api.ts` boundary:** Panel talks to the browser strictly through `peach-panel/glic-bridge/` and the Service Mesh—never directly mutating tabs or bypassing `HostGuard`.
- [ ] **Zero dead/mocked controls:** Every model selector, toggle, approval button, and `/skill` action binds to real persisted Service Mesh state and produces an observable effect.

### D. Desktop & Mobile Shell Gates
- [ ] **macOS (`chromium-mac`):** Launches cleanly from Finder, browses normally, executes an Actor click + form fill via `HostGuard` with zero Google account, and gates `needs_presence` with Touch ID.
- [ ] **Windows (`chromium-win`):** Same functional bar with Windows Hello for `needs_presence` and DirectML/Vulkan local inference.
- [ ] **Android (`chromium-android`):** Real Chromium APK (`enable_glic = true`, `is_desktop_android = true`) mounting `peach-panel` in Android `BottomSheet`, running `LiteRtLmAdapter` + `BiometricGate` + `AgentForegroundService`, verified on real physical hardware (or LimRun cloud device).
- [ ] **iOS (`chromium-ios`):** Entitled Blink build keeps `use_icf = false` (prevents Release gray-paint regression), isolates BrowserEngineKit XPC extensions cleanly, mounts `peach-panel` in a SwiftUI sheet, and never silently falls back to `WKWebView`.

### E. Red Flags (Instant Rejection)
1. Introducing a new `WKWebView`, `android.webkit.WebView`, or Chrome extension host loop.
2. Catching a `HostGuard` denial or HTTP error and faking success in the UI.
3. Hardcoding Google's Gemini endpoints or requiring Google AI Plus/Pro/Ultra for Actor actuation.
4. Committing compiled binaries, APKs, `.framework` bundles, or `.mjs` build artifacts to git.
5. Running local Chrome / `pytest` / overlay tests on the owner's Mac instead of remote CI / allowed headless native builds (see `AGENTS.md`).
