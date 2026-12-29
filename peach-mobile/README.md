# peach-mobile

Mobile browser host module (Android and iOS) implementing the [peach-code](../peach-code/README.md) v2 host contract and enforcing all proposal safety checks through [peach-agent](../peach-agent/README.md) (`HostGuard`).

## Responsibilities

- **Browser surface & extraction:** Render live web pages, extract structured v2 observations (`text`, `elements`, `options`, `boxes`, `frames`, `dialogs`, `barrier`, `complete`), and track stale/closed surfaces.
- **Host-boundary safety (`HostGuard`):** Validate every incoming proposal (single step, `batch`, `press`, `invoke_tool`, `navigate`, `get`) through `peach.agent.HostGuard` using exact-origin `HostGuard.isNamedIn(url, written)` for local-network checks before dispatching input.
- **Model execution:** Connect to local on-device models (e.g., LiteRT-LM) and/or owner-authorized remote models behind the pluggable `ModelRouter` seam (see [ADR-0003](../docs/decisions/ADR-0003-owned-agent-loop-and-host-guard.md)).
- [ADR-0004](../docs/decisions/ADR-0004-chromium-mac.md) selects plain Chromium. Android follows the Mac build.

## Status

The existing [Android WebView host](android/) is preserved for reference. Further WebView work is paused.
