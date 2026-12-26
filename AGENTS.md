# Working in this repository

## Do not run tests on this Mac

The owner works on this machine and has said, twice, to stop: test runs are extremely
disruptive here. That covers the whole suite, not only the overlay tests. Tests start
Chrome over and over, and `tests/test_overlay.py`, `tests/test_thumbnail.py`,
`loader/smoke.py` and any `peach client --thumbnail` run also put the overlay window on
the screen.

Do not run `pytest`, the benchmarks, `loader/smoke.py` or `peach client` here. Ask the
owner where to verify instead. The options are a Linux container under Xvfb (OrbStack:
`orbctl start`, then `orbctl stop`), which shows nothing on the desktop, or the release
workflow's own runners.

## Checks

- `ruff check src` has 26 known findings; do not add to them. It starts nothing and is fine to run.
- Chrome on Linux does not start when `TMPDIR` is a long path. A test that sets `TMPDIR`
  for a browser must use a short directory, not one under pytest's `tmp_path`.
- Every push to `main` publishes a release, so work on a branch.
