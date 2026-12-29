# peach-scan

Authorized browser measurement, VisibleV8 native script tracing, offline HTTP replay, floating thumbnail overlay, and the `peach` CLI package.

## Contents

- [`src/peach/`](src/peach/) — Python `peach` package (`cli.py`, `client.py`, `scanner.py`, `analysis.py`, `vv8.py`, `cdp.py`, `bidi.py`, `replay.py`, `thumbnail.py`, `companion.py`, `reader.py`, `lab.py`).
- [`tests/`](tests/) — Scanner, client, replay, companion, overlay, and release tests plus `fixtures/lab_inband_tamper/`.
- [`lab/`](lab/) — Loopback measurement test pages served by `peach lab`.
- [`docker/`](docker/) — VisibleV8 Linux x86_64 Docker image definition (`Dockerfile`, `entrypoint.sh`).
- [`examples/`](examples/) — Authorized loopback measurement recipes (`lab.yaml`).
- [`scripts/scan-sites.py`](scripts/scan-sites.py) — CI helper used by `.github/workflows/scan-sites.yml`.
- [`VALIDATION.md`](VALIDATION.md) — Measurement scope and acceptance checks.

## Lint & Tests

- Lint locally: `ruff check peach-scan/src` (do not add beyond baseline findings).
- Run tests only on GitHub Actions (`test.yml`), never locally on the owner's Mac (see [AGENTS.md](../AGENTS.md)).
