# `peach-core`

Shared **Chromium core integration & local Service Mesh** for Windows, macOS, Linux, Android, and entitled iOS-Blink.

- `chromium/` — Per-OS `args.gn` templates, Chromium milestone pin, and minimal patch queue.
- `glic-host/` — `chrome/browser/glic/` + `components/skills/` host wiring (`--glic-guest-url`, zero Google-account gating).
- `actor-adapter/` — `AnnotatedPageContent` → `ObservationMessage` and `HostGuard`-approved `ProposalMessage` → `chrome/browser/actor/tools/`.
- `dom-ai-bridge/` — Rewires `chrome/browser/ai/` so website `window.LanguageModel` & `navigator.modelContext` hit Peach's Model Mesh.
- `service-mesh/` — Local runtime plane: `HostGuard` boundary, `ModelRouter`, `RemoteEgressConsent`, local inference adapters, `SKILL.md` gate, and `AgentCheckpoint` storage.

See [`docs/ARCHITECTURE_MAP.md`](../docs/ARCHITECTURE_MAP.md) for ownership rules and review gates.
