## Summary

- Issue: #<number>
- Module(s): `mod:...`
- ADR (if applicable): `docs/decisions/ADR-...`

## Verification

- [ ] `ruff check src` adds no new findings
- [ ] Contract checks pass (`tests/test_spec_messages.py`, `messages-v2.examples.json`)
- [ ] Zero committed build artifacts (`*.mjs`, APKs, lockfile spikes) or unrelated cruft
- [ ] GitHub Actions `test.yml` green on Linux and Intel Mac (no tests/Chrome run locally on owner's Mac)
