# `peach-mobile/chromium-android`

Thin Android packaging and OS bridge over `peach-core` (Chromium Android with `enable_glic = true`, `is_desktop_android = true`) + `peach-agent` + `peach-panel`.

- **Belongs here:** Android Chromium APK packaging, Android `BottomSheet` host wiring (`glic_side_panel_coordinator_android`), `LiteRtLmAdapter`, `BiometricGate` (`needs_presence`), `AgentForegroundService` (background execution), `SKILL.md` share/import intent.
- **Forbidden here:** System `android.webkit.WebView`, `peach_page.js`, or duplicate Compose chat UIs (salvage `BiometricGate.kt` and `AgentForegroundService.kt` from legacy `peach-mobile/android/`).
