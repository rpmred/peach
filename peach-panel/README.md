# `peach-panel`

The **single** shared Agent/Chat UI loaded by Chromium's `glic-host` (`--glic-guest-url`) across Windows, macOS, Linux, Android (`BottomSheet`), and iOS (Sheet).

- `app/` — Chat stream, streaming markdown, approval/tool-call cards, tab-context chips, model picker, provider/API-key settings, conversation history, and `/` `SKILL.md` picker.
- `glic-bridge/` — Typed TypeScript adapter over Chromium's `glic_api.ts` and `peach-core/service-mesh/`.

**Rule:** Never build duplicate native chat/model-picker/settings UIs in SwiftUI, Compose, or Win32. See [`docs/ARCHITECTURE_MAP.md`](../docs/ARCHITECTURE_MAP.md).
