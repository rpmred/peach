# ADR-0001: Browser Base Remains Open Behind the `peach-code` Adapter Seam

- **Date:** 2026-12-28
- **Status:** Proposed / Open (no browser base selected yet; none built or verified)

## Context

Desktop and mobile need a clean path to a daily-driver browser without blocking `peach-code` and `peach-agent` development. Three concrete options are on the table, and **none has been built or benchmarked end-to-end yet**:

1. **DuckDuckGo (`duckduckgo/Android`, `duckduckgo/apple-browsers`, Apache 2.0):** Clean daily-driver browser on Android/iOS/macOS with the freest license and zero 100 GB Chromium builds (uses system WebView/WKWebView, auto-patched by Google/Apple). Tradeoffs: no open Windows source; Android WebView blocks Google OAuth sign-in and lacks Chromium's `chrome/` Actor/offscreen layer.
2. **Plain Chromium (BSD):** Full `chrome/` Actor hands, `ai_page_content.mojom`, Android `OffscreenRenderingManager`, and zero third-party browser bloat or 1,674-patch rebase tax. Tradeoffs: requires building/maintaining our own UI chrome and Linux 100 GB+ Android/iOS builds.
3. **Brave (`brave-core`, MPL-2.0):** Single upstream repo across Windows/macOS/Linux/Android/iOS with Android extensions already wired. Tradeoffs: heavy bloat to switch off, 1,674 patches (~1,057 commits/month), and unverified Origin switches + `chrome/` Actor support on Android/iOS.

## Decision

1. **Do NOT lock in Brave, Plain Chromium, or DuckDuckGo before measuring.** All three remain open candidates in Spike #4 (`M3`).
2. **Keep the `peach-code` adapter seam strictly decoupled** so the agent stack (`peach-code`, `peach-agent`, `HostGuard`, real-browser & real-model E2E verification) can be finished, reviewed, and tested independently of the final browser base.
