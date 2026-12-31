# `peach-mobile/chromium-ios`

Thin iOS packaging and OS bridge for **entitled Chromium/Blink on iOS** + `peach-agent` + `peach-panel`.

- **Belongs here:** BrowserEngineKit entitlements & XPC extensions (`WebContent`/`Rendering`/`Networking`), Blink build config (must keep `use_icf = false` to avoid Release gray-paint regression), thin SwiftUI sheet mounting Glic `WebContents`, Face ID (`LAContext`) for `needs_presence`, MLX/`llama.cpp` local model hook, `SKILL.md` share/import.
- **Forbidden here:** Silent `WKWebView` fallback on entitled builds, `use_icf = true`, duplicate SwiftUI chat UIs, or importing unrelated app veneers.
