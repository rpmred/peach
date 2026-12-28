# Project Management Standard (GitHub-Native, Multi-Agent)

This document defines the lightweight GitHub-native project management system for **Peach** (`rpmred/peach`) and serves as a reusable template for our other product repositories.

## 1. Core Principles

1. **One trunk (`main`)**: All verified module work merges to `main` via short-lived branches once CI passes. Never run 50+ commits on unmerged parallel branches.
2. **GitHub Issues are the single task backlog**: No coordinating architecture or task ownership by trading edits in draft markdown files. Every active workstream maps to a GitHub Issue.
3. **One schema source of truth**: Shared contracts (`peach-code/`) change on `main` with valid + invalid examples and CI validating every consumer (`peach-agent`, desktop, mobile).
4. **Decisions live in append-only ADRs (`docs/decisions/`)**: Owner decisions are recorded once in numbered ADRs (`ADR-NNNN-*.md`) so agents never overwrite or lose them.
5. **Spikes stay isolated**: Throwaway proofs (`android-away-trial`, engine probes) are labeled `type:spike` with an explicit exit criterion and pruned once findings are recorded.

## 2. Standard Labels (Reusable Across All Products)

| Group | Labels | Meaning |
|---|---|---|
| **Module** | `mod:code`, `mod:agent`, `mod:desktop`, `mod:mobile`, `mod:browser-core`, `mod:scan`, `mod:pm` | Primary owner / touched area |
| **Type** | `type:contract`, `type:feature`, `type:bug`, `type:spike`, `type:handoff`, `type:decision` | Nature of work |
| **Priority** | `P0-blocker`, `P1-next`, `P2-later` | Execution order |

## 3. Milestones

- **M1: Contract v2 & Trunk Consolidation** — Single `main`, unified schema v2.1 + `model-v2`, CI covering all modules, worktree hygiene.
- **M2: Fast Controlled Agent Loop & Host Guard** — Host wiring for `batch`, `press`, `hover`, `select` (`options`), `invoke_tool`, parallel `get`, and standalone `HostGuard`.
- **M3: Unified Chromium Browser Core** — Shared Chromium/Brave ("reverse Electron") base across desktop, Android, and iOS (with entitlement) behind thin platform chrome & adapters.
- **M4: Real-Site Safety, Handoff & Biometric Grants** — Live handoff, §8b passive follow overlay, cross-origin iframes, hardware biometric presence, and passkeys.

## 4. Multi-Agent Workflow Rules

1. **Before starting work:** Run `git fetch origin` and check open issues for your module (`gh issue list -l mod:<module>`).
2. **Branch & worktree hygiene:** Create one clean branch per issue (`<module>/#<issue>-<slug>`) from `origin/main`. Remove merged or expired worktrees promptly; keep at most one active worktree per agent session.
3. **Contract changes (`peach-code/`):** Require `type:contract`, updates to schemas + examples + `spec-v2-draft.md` in the same PR, and green CI across Python, Kotlin JVM/JS/Native, and Android jobs.
4. **Updating sibling agents:** When landing a cross-module change (contract, shared guard, or architecture decision), post/update a `type:handoff` issue referencing the merged `main` commit SHA and exact rebase/adoption steps.
5. **Optional Projects v2 board:** If you want a cross-repo visual board across all products, authorize `gh auth refresh -s project,read:project` once and attach each repo's issues to a single user-level GitHub Project.
