# Working in this repository

## What Peach is for

The owner's rule, stated on 27 December 2026: Peach is a browser runtime that is as useful
as possible to humans. It is not something for scammers, or for scaling botnet activity. To
do what humans want, it has to be undetectable as an agent.

The README used to say that Peach does not disguise automation. Do not put that back. Until
the undetectable part is built, say that it is not.

## Do not run tests on this Mac

The owner works on this machine and has said, twice, to stop: test runs are extremely
disruptive here. That covers the whole suite, not only the overlay tests. Tests start
Chrome over and over, and `peach-scan/tests/test_overlay.py`, `peach-scan/tests/test_thumbnail.py`,
`peach-release/smoke.py` and any `peach client --thumbnail` run also put the overlay window on
the screen.

Do not run `pytest`, the benchmarks, `peach-release/smoke.py` or `peach client` here. The owner
wants tests run on a remote Linux machine: push the branch and `.github/workflows/test.yml`
runs the suite on GitHub's Linux and Intel Mac runners. Follow it with
`gh run watch` and read failures with `gh run view --log-failed`.

The one exception the owner chose, on 27 December 2026, is `peach-release/idle-check.sh`, installed
as a launch agent. It checks each new release once, without the overlay, and only after ten
minutes with nobody at the Mac. Leave those limits in place, and do not start it by hand.

## Checks

- `ruff check peach-scan/src` has 26 known findings; do not add to them. It starts nothing and is fine to run.
- Chrome on Linux does not start when `TMPDIR` is a long path. A test that sets `TMPDIR`
  for a browser must use a short directory, not one under pytest's `tmp_path`.
- Every push to `main` publishes a release, and the owner wants that used: default to
  committing, pushing and cutting a new release over leaving work unpushed or asking
  first. For a code change, push a branch so `test.yml` runs the suite, then merge to
  `main`. A release is only published if it passes on Linux and an Intel Mac.
- This preference does not lift the rule above: no tests, Chrome or overlay on this Mac
  without being asked for that run.

## Run every major subsystem

The owner's rule: each major subsystem is run for real as part of any work on it. "It
needs something this Mac does not have" is a reason to run it elsewhere, not to skip it.

- `client`, `analyze`, `compare`, `replay`, the overlay and the companion run in
  `test.yml` on GitHub's Linux and Intel Mac runners.
- `scan` against real sites: `gh workflow run scan-sites.yml -f sites="…"`, then
  `gh run download` the `captures` artifact and run `peach analyze` on it here. Analysis
  is plain Python and starts no browser. Do not rerun the scan to re-analyze.
- `scan` runs in the `scan` job of `test.yml` and in `verify-scan` of `release.yml`: it
  builds `peach-scan/docker/Dockerfile` on the VisibleV8 project's published base and scans the lab.
  It cannot run on this Mac, which is ARM; peach refuses emulation.
- The Firefox adapter runs against the runner's own Firefox in
  `peach-scan/tests/test_firefox_native.py`. On Linux the workflows set `PEACH_REQUIRE_FIREFOX`, so
  that test fails instead of skipping if Firefox is missing.
- `pytest -rs` in the workflows lists every skipped test and why. Read that list: a
  subsystem whose test was skipped has not been run.

## Project management and module coordination

Peach uses **GitHub Issues, Milestones, Labels, and append-only ADRs** ([docs/PM.md](docs/PM.md),
[docs/decisions/](docs/decisions/README.md)). Do not coordinate module ownership or contract edits
by trading diverging branches or editing draft markdown files in isolation.

- **`main` is the single trunk:** Branch from `origin/main` for one GitHub Issue (`<module>/#<n>-<slug>`),
  push for CI (`test.yml`), and merge back to `main` once green. Keep at most one active worktree per session.
- **Check your module queue first:** Run `gh issue list --repo rpmred/peach -l mod:<module>` (use
  `mod:desktop`, `mod:mobile`, `mod:agent`, `mod:code`, `mod:browser-core`, `mod:scan`).
- **`peach-code/` is the single contract source of truth:** Never edit `messages-v2.schema.json`,
  `model-v2.schema.json`, or `spec-v2-draft.md` without updating examples and running CI across all
  modules. Do not commit generated build artifacts (such as compiled `.mjs` bundles) or throwaway
  experiment spikes into the repository.
- **Policy enforcement:** All hosts enforce proposal safety through the shared `HostGuard` (`Guard.kt`)
  on the host boundary, using `HostGuard.isNamedIn(url, written)` for exact-origin local-network checks.
- **Browser direction:** See [ADR-0001](docs/decisions/ADR-0001-chromium-everywhere-and-adapter-seam.md)
  (open: no browser base is chosen yet, see issue #4; the adapter seam stays intact so `peach-code` and
  `peach-agent` remain decoupled from engine trials).
