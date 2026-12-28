## Summary

- Issue: #<number>
- Module(s): `mod:...`
- ADR (if applicable): `docs/decisions/ADR-...`

## Verification

- [ ] `ruff check src` adds no new findings
- [ ] Contract checks pass (`tests/test_spec_messages.py`, `messages-v2.examples.json`)
- [ ] `peach-agent` JS bundle rebuilt & verified (`gradle extensionAgent` + `same-build.py`) when Kotlin changed
- [ ] GitHub Actions `test.yml` green on Linux and Intel Mac (no tests/Chrome run locally on owner's Mac)
