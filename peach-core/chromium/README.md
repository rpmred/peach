# `peach-core/chromium`

Owns Chromium build configuration and minimal upstream patches across all 5 targets (macOS, Windows, Linux, Android, iOS-Blink).

- **Belongs here:** Per-OS `args.gn` templates (`enable_glic = true`, `is_desktop_android = true` on Android, `use_icf = false` on iOS Blink), `source_updates.gni` / `deps_updates.gni` hooks, milestone/security-lag tracking.
- **Forbidden here:** Agent prompts, UI screens, or wide forks of upstream Chromium files where a GN override suffices.
