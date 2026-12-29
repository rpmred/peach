# peach-release

Self-updating release loader, relocatable stage-2 platform archive builders (`Darwin-arm64`, `Darwin-x86_64`, `Linux-x86_64`), checksum verification, and native Apple Silicon release checks.

## Scripts

- `next-version.sh` — Computes the next `vN.NN` release tag.
- `build-stage2.sh` / `build-stage1.sh` / `stage1.sh` — Builds the relocatable Python + Tk + `peach-scan` + `peach-desktop/extension` archives and SHA-256-pinned `dist/peach` loader.
- `verify-apple-archive.sh` — Verifies the `Darwin-arm64` checksum, required payload paths, and Mach-O `arm64` slices on Intel macOS before publication.
- `smoke.py` — End-to-end release smoke test (run on GitHub Actions / native Apple Silicon checks, never manually on the owner's Mac while working).
- `check-apple-silicon.sh`, `unchecked-apple-silicon.sh`, `retry-apple-silicon.sh`, `idle-check.sh` — Post-publish native Apple Silicon verification and idle checker.
