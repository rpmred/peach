# Working in this repository

## Do not open windows on the desktop

`tests/test_overlay.py`, most of `tests/test_thumbnail.py`, `loader/smoke.py` and any
`peach client --thumbnail` run open the overlay window on the screen of whoever is at this
Mac. The owner finds that extremely disruptive. Do not run them here.

Run the suite locally without them:

```sh
.venv/bin/pytest --deselect tests/test_overlay.py --deselect tests/test_thumbnail.py
```

Run the window tests where nobody sees them, in a Linux container under Xvfb (OrbStack:
`orbctl start`, and `orbctl stop` afterwards). The release workflow also runs them on its
own runners.

Chrome is started headless by peach and shows nothing, so the other tests are fine.

## Checks

- Tests: the command above. `ruff check src` has 26 known findings; do not add to them.
- Chrome on Linux does not start when `TMPDIR` is a long path. A test that sets `TMPDIR`
  for a browser must use a short directory, not one under pytest's `tmp_path`.
- Every push to `main` publishes a release, so work on a branch.
