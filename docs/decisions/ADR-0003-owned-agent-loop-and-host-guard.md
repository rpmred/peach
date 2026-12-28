# ADR-0003: Own and Accelerate the Agent Loop; Enforce Policy in Standalone `HostGuard`

- **Date:** 2026-12-28
- **Status:** Accepted
- **Owner decision:** Ryan (28 December 2026)

## Context

An earlier spec draft proposed freezing `peach-agent` while building the browser. However, across every browser platform Peach must manage its own agent loop rather than relying on users pasting an API key for an off-device model—specifically so Peach can **control** execution safety and **speed up** common browser tasks.

## Decision

1. **Unfreeze and own the agent runtime (`peach-agent` / `peach-core`)** with a **pluggable Model Router** supporting local on-device models (LiteRT-LM / llama.cpp), user-permitted remote API models, hybrid escalation, and deterministic fast-paths (`batch`, `invoke_tool`, parallel `get`)—replacing the earlier hard local-only restriction.
2. **Upgrade the v2 contract (`peach-code`) for completeness, security, and speed** (including all 21 PR #10 security fixes: link-ref `get`, `source: "host"` tool trust, grant expiry/scope checks, exact-origin `HostGuard.isNamedIn` SSRF checks, `options`, `frames`, `press`, `hover`, `batch`, `invoke_tool`, `status`/`user_action`, `not_sure`, and `model-v2.schema.json`).
3. **Keep `HostGuard` strictly on the host boundary** and **refactor `Agent.kt` next** from its current mutable-flag `JsonObject` implementation into typed `@Serializable` sealed protocol/state models with real checkpoint persistence and a real-web replay evaluation harness.
4. **Keep the repository cruft-free:** No committed compiled `.mjs` build artifacts, no offline Mind2Web JSON dumps, and no throwaway spikes merged to `main`.

## Consequences

- Multi-field form fills, site tools, and multi-page comparisons cut round-trip LLM latency dramatically on-device.
- Safety invariants (secret fields, form-submit grants, grave account/money/access actions, unclear-send non-repetition, local-network denial) hold uniformly regardless of host or planner.
