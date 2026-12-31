# `peach-core/glic-host`

Configures Chromium's native `chrome/browser/glic/` and `components/skills/` (`SkillsService` / `SKILL.md`) to host Peach's own side panel / bottom sheet without any Google account or Google cloud dependency.

- **Belongs here:** `--glic-guest-url` wiring to `peach-panel/`, removal of Google-account/tier eligibility gates, desktop side panel + Android `BottomSheet` + iOS Sheet mount points, `SkillsService` bridge.
- **Forbidden here:** Chat UI markup, LLM HTTP clients, or Google Gemini endpoints.
