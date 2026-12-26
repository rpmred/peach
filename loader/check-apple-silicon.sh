#!/bin/sh
# Run a published release on this Apple Silicon Mac, as a user who has just downloaded it
# would, and note the result on the release. Usage: check-apple-silicon.sh VERSION, as
# printed by unchecked-apple-silicon.sh. Needs an Apple Silicon Mac with Chrome, and gh.
# It starts Chrome and puts the overlay on this Mac's screen for a few seconds.
set -eu
version=$1
[ "$(uname -sm)" = "Darwin arm64" ] || { echo "check-apple-silicon: not an Apple Silicon Mac" >&2; exit 1; }
smoke=$(cd "$(dirname "$0")" && pwd)/smoke.py
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# The first stage pins the archive's SHA-256, so running it also checks the two belong together.
gh release download "v$version" --pattern peach --dir "$work"
chmod +x "$work/peach"

# Twice before giving up: one failure can be the machine, two is the build.
if python3 "$smoke" "$work/peach" "$version" || python3 "$smoke" "$work/peach" "$version"; then
    notes=$(gh release view "v$version" --json body --jq .body)
    gh release edit "v$version" --notes "$notes

Checked on Apple Silicon."
else
    gh release edit "v$version" --prerelease
    echo "check-apple-silicon: v$version does not run here; it is no longer the latest release" >&2
    exit 1
fi
