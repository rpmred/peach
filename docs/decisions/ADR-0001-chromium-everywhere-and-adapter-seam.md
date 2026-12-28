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

## What the choice is measured on

The owner has named these. Each candidate gets evidence for every line in issue #4, or the words "not measured".

1. **It is a really good browser for the person first,** and stays out of their way, on desktop and on phones.
2. **The agent can work while the person is in another app,** or not at the phone at all, as well as beside them on the same page.
3. **Keeping Chromium's own agent parts is "pretty pretty important"** (`chrome/` actor code, page content for models, drawing off screen).
4. **Android's system WebView is not ruled out.** Its limits count against it, and so does the cost of building an engine against the others.
5. What it costs to build and to keep patched, sign-in with Google, web standards, and where Apple allows another engine.

The decision is due when every line is filled in for all three. It is the owner's.
