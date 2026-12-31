# `peach-desktop/chromium-mac`

Thin macOS packaging and OS bridge over `peach-core` (Chromium) + `peach-agent` + `peach-panel`.

- **Belongs here:** `.app` bundle packaging/signing (must launch cleanly from Finder per ADR-0004), Touch ID (`LAContext`) bridge for `needs_presence`, local MLX/`llama.cpp` runtime hook, Chrome desktop `SKILL.md`/LevelDB profile importer.
- **Forbidden here:** `WKWebView`, duplicate Swift agent loops, or native chat UIs (legacy `peach-desktop/macos/` is archived reference only).
