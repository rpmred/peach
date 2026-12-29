# Examples

`lab.yaml` is a local authorized Chrome example.

For a VisibleV8 scanner, build one supplied `peach-scan/docker/Dockerfile` with a real verified native base image digest and engine release. The supplied recipe is immutable-image assembly scaffolding, not a bundled working native Chromium binary. Run the `docker build` from the repository root, after supplying the real `FROM` digest.

Only exact, fully pinned `repo/image@sha256:<64 hex chars>` references are accepted. `--remote-docker-context` supplies an explicit authenticated remote native x86_64 Linux Docker daemon for an Apple Silicon development host.

This directory contains no downloads, production bot-defense test targets, cookies or impersonated browser profiles.
