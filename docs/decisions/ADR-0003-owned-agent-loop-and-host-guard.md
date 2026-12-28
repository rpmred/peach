# ADR-0003: Own and Accelerate the Agent Loop; Enforce Policy in Standalone `HostGuard`

- **Date:** 2026-12-28
- **Status:** Accepted
- **Owner decision:** Ryan (28 December 2026)

## Context

An earlier spec draft proposed freezing `peach-agent` while building the browser. However, across every browser platform Peach must manage its own agent loop rather than relying on users pasting an API key for an off-device model—specifically so Peach can **control** execution safety and **speed up** common browser tasks.

## Decision

1. **Unfreeze and actively evolve `peach-agent` (Kotlin Multiplatform)** as our owned, controllable, fast browser agent loop.
2. **Upgrade the v2 contract (`peach-code`) for both completeness and speed:**
   - Completeness: `options`/`selected` on comboboxes, `frames`, `dialogs`, `press`, `hover`, `upload`/`download`, `surface.state: "closed"`, `hello.presence: "device_lock"`, `finished.outcome: "not_sure"`, §8b `status`/`user_action`, `receipt.new_surface`, and `model-v2.schema.json`.
   - Speed & control: compound `batch` proposals (1–20 steps per turn), `invoke_tool` for deterministic host/WebMCP fast paths, and parallel `get` (`parallel_get` + `get_result`) for multi-page comparisons.
3. **Move safety enforcement to standalone host-side `HostGuard` (`Guard.kt` / `PeachGuard`):** Every browser host validates every incoming proposal—including every sub-step of a `batch` and every `invoke_tool` call—through the same shared guard before sending real input.

## Consequences

- Multi-field form fills, site tools, and multi-page comparisons cut round-trip LLM latency dramatically on-device.
- Safety invariants (secret fields, form-submit grants, grave account/money/access actions, unclear-send non-repetition, local-network denial) hold uniformly regardless of host or planner.
