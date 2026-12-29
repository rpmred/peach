# ADR-0004. Build Peach on plain Chromium, starting on Mac

Accepted 29 December 2026 for issue #4. This supersedes the open browser choice
in [ADR-0001](ADR-0001-chromium-everywhere-and-adapter-seam.md).

## Decision

Build the full Chromium browser as Peach on macOS. Keep its tabs, profiles,
extension support and other everyday browser features. The existing WebView
hosts remain available for reference. Pause work on them and other engine
trials. Android follows the Mac work.

Chromium includes the Actor and page description code we want to evaluate.
Keep browser-specific calls in a small adapter. Preserve the shared
`peach-code` contracts, `peach-agent` loop and host-side `HostGuard`.

## What remains to prove

The first build must launch from Finder, browse normally and use Actor to
press a button on a controlled page without a Google account or service.
The decision alone establishes none of these results. If the check fails,
report the failure before proceeding.

Prefer build options and separate Peach files. Track upstream changes and
security update lag. Use a maintained stable base before everyday browsing.
