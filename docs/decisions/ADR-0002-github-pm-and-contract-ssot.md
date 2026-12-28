# ADR-0002: GitHub-Native Project Management and Single Contract Source of Truth

- **Date:** 2026-12-28
- **Status:** Accepted
- **Owner decision:** Ryan (28 December 2026)

## Context

Peach split across four modules (`peach-code`, `peach-agent`, `peach-desktop`, `peach-mobile`) and spawned 15 local worktrees with three diverging versions of `messages-v2.schema.json`, a spec 292 lines ahead of all code branches, and zero GitHub issues or merges to `main`.

## Decision

1. **Use GitHub Issues, Milestones, Labels, and repo-level ADRs** (do not introduce Linear at this time).
2. **Consolidate all active work onto `main`** and enforce trunk-based integration: short-lived issue branches merge back to `main` once `.github/workflows/test.yml` passes.
3. **`peach-code/` on `main` is the sole contract source of truth:** `messages-v2.schema.json`, `model-v2.schema.json`, `messages-v2.examples.json`, and `spec-v2-draft.md` are always updated together and validated in CI.
4. **Agent handoffs happen via GitHub `type:handoff` issues + updated module docs** rather than editing running sibling worktrees directly.

## Consequences

- Zero extra SaaS tooling; works natively with `gh`, PRs, CI, and releases across Peach and all other repositories.
- Eliminates silent multi-agent contract drift and stale worktree sprawl.
