# ADR-0001: Chromium Everywhere ("Reverse Electron") Behind the Adapter Seam

- **Date:** 2026-12-28
- **Status:** Accepted (working direction; mobile build mechanics to be validated by spike)
- **Owner decision:** Ryan (28 December 2026)

## Context

Desktop and mobile started as separate tracks under the assumption that mobile required building a full browser while desktop could stay a thin extension. Empirically:
- Desktop Chrome extension (`chrome.debugger`) shrinks page height by 56 px and requires incognito (detectable; fails Rule 11).
- Mobile GeckoView lacks 3,523 MDN web features (Payment Request, Digital Credentials, FedCM, WebGPU), and Android Play policies ban Accessibility-driven autonomous agents.
- Both desktop and mobile independently converged on Chromium (whose `chrome/` layer already includes in-process Actor hands, `ai_page_content.mojom`, and Android `OffscreenRenderingManager`).
- We hold Apple's alternative-browser-engine entitlement on iOS, enabling Chromium on iOS as well.

## Decision

1. **Direction:** Prefer **one shared Chromium core everywhere** (desktop, Android, and iOS via our entitlement) with platform-specific UI chrome ("reverse Electron": shared browser engine/core, thin native OS chrome and lifecycle hooks).
2. **Decoupling preserved:** Keep the `peach-code` JSON protocol and thin host-adapter seam intact (`hello` capability negotiation, `ChromePage`-style engine interface) so `peach-code` and `peach-agent` have **zero dependency** on how the Chromium mobile/desktop shell shakes out.
3. **Existing baselines:** Preserve `peach-desktop/engines/` (engine test bed) and `peach-mobile/` (GeckoView baseline) on `main` until the unified Chromium/Brave build spike (`M3`) proves daily-driver viability and CI buildability.

## Consequences

- `peach-code` and `peach-agent` progress immediately at full speed (`M2`) without waiting on Chromium build infrastructure.
- Desktop and Mobile agents share one target browser-core architecture instead of maintaining incompatible forks.
- Build infrastructure (Linux 100 GB+ disk / CI builder for Android Chromium + macOS Xcode build for iOS) must be scoped explicitly in `M3`.
