# peach-code

This directory is the **single source of truth** for Peach's cross-module data contracts. Hosts (`peach-desktop`, `peach-mobile`, future unified Chromium core) and the shared agent (`peach-agent`) validate against these schemas in CI.

## Contracts

* **[messages-v2.schema.json](messages-v2.schema.json)** — Active v2 host ↔ agent JSON contract (`hello`, `task`, `observation`, `proposal` including `batch` / `press` / `hover` / `invoke_tool` / `upload` / `download`, `decision`, `receipt`, `grant`, `presence`, `control`, `handoff`, `status`, `user_action`, `get`, `scan`, `wall`, `adjustment`, `approval`, `error`).
* **[messages-v2.examples.json](messages-v2.examples.json)** — Shared valid and invalid examples validated by both Python (`tests/test_spec_messages.py`) and Kotlin (`peach-agent`).
* **[model-v2.schema.json](model-v2.schema.json)** — Internal agent ↔ host model-adapter contract (`askModel` and `modelAnswer`).
* **[spec-v2-draft.md](spec-v2-draft.md)** — Full protocol semantics, safety rules, and owner decisions (every JSON block in the spec is validated against `messages-v2.schema.json` in CI).
* **[observation-v1.schema.json](observation-v1.schema.json)** & **[examples.json](examples.json)** — Legacy v1 heading-only observation contract kept for `PageContext` compatibility.

## Contract Change Rules

1. Never edit `messages-v2.schema.json`, `model-v2.schema.json`, or `spec-v2-draft.md` in isolation across diverging branches—update them together in one PR against `main` with valid + invalid examples in `messages-v2.examples.json`.
2. Every host enforces policy using the shared `HostGuard` rules in `peach-agent` (`Guard.kt` / `PeachGuard`) so neither our own loop nor any external agent can bypass origin, secret-field, submit, or grave-action checks.
3. Keep browser handles, cookies, model endpoints, and transport details out of this directory.
