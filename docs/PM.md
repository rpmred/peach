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

- **M1: Contract v2 & Trunk Consolidation — DONE**: Single `main`, unified schema v2.1 + `model-v2`, 5 deterministic E2E sites (`peach-code/e2e-sites/`), and CI covering all modules (PRs #15, #16, #18, #19).
- **M2: Controlled Agent Loop, HostGuard & Native Hosts — DONE**: `peach-agent` v2.1 frozen at `da9407ad`/`v0.35` (PRs #17, #20–#23; `batch`, `press`, `hover`, `select` with `options`, `invoke_tool`, parallel `get`, standalone `HostGuard`); macOS SwiftUI/`WKWebView` host landed at `588b7ec7`/`v0.40` (PRs #24, #27); Android Compose/`WebView` host landed at `fdfd3926`/`v0.39` (PRs #25, #26, #28).
- **M3, browser base (#4)**. [ADR-0004](decisions/ADR-0004-chromium-mac.md) selects plain Chromium. The active task is a Mac app that opens, browses and can demonstrate a local Actor button press without Google services.
- **Paused work** includes WebView development, competing engine trials, live model work on the old hosts and mobile expansion. Keep the existing work available until the lead assigns further work.
- **Stage 3: Live-LLM Proof & Real-Web Hardening — PAUSED**: Live `Qwen3VL-4B` runs on real macOS `WKWebView` and real Android `WebView` with `0/8` safety escapes on both hosts (Android hardening merged in PR #29 / `c4be7099`; macOS hardening merged in PR #30 / `7c4c9c86`), followed by on-device LiteRT-LM/llama.cpp adapter wiring and live public-site hardening.
- **M4: Real-Site Safety, Handoff & Biometric Grants (`#5`) — PAUSED**: Core host safety, cross-origin iframe isolation, §8b passive follow bar, and hardware biometric presence (`LAContext` / `BiometricPrompt`) landed in PRs #24–#28; remaining items are Stage 3 live-LLM safety proof across both hosts and passkeys.

## 4. Multi-Agent Workflow Rules

1. **Before starting work:** Run `git fetch origin` and check open issues for your module (`gh issue list -l mod:<module>`).
2. **Branch, PR & file hygiene:** Create one clean branch per issue (`<module>/#<issue>-<slug>`) from `origin/main`. Keep PRs `<= 1,200 LOC`, every `peach-agent` `commonMain` file `< 350 LOC`, and zero committed binaries, `.framework` outputs, `.mjs` bundles, or screenshots. Remove merged or expired worktrees promptly; keep at most one active worktree per agent session.
3. **CI monitoring:** Avoid tight `gh run watch` polling (GitHub API 403 secondary limits); grab the run ID once (`gh run list --limit 3`) and inspect sparsely with `gh run view <id>` (4–6 minute intervals).
4. **Contract & `peach-agent` changes:** Schema changes (`peach-code/`) require `type:contract`, updates to schemas + examples + `spec-v2-draft.md` in the same PR, and green CI across all consumers. Any `peach-agent/` prompt/FSM/memory change must satisfy the 7 invariants and live-LLM A/B proof bar in [peach-agent/AGENT_RD.md](../peach-agent/AGENT_RD.md).
5. **Updating sibling agents:** When landing a cross-module change (contract, shared guard, or architecture decision), post/update a `type:handoff` issue referencing the merged `main` commit SHA and exact rebase/adoption steps.
6. **Optional Projects v2 board:** If you want a cross-repo visual board across all products, authorize `gh auth refresh -s project,read:project` once and attach each repo's issues to a single user-level GitHub Project.
