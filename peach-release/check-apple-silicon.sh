#!/bin/sh
# Run a published release on this Apple Silicon Mac, as a user who has just downloaded it
# would, and note the result on the release. Usage: check-apple-silicon.sh VERSION
# [--no-overlay], with VERSION as printed by unchecked-apple-silicon.sh. Needs an Apple
# Silicon Mac with Chrome, and gh. It starts Chrome and, without --no-overlay, puts the
# overlay on this Mac's screen for a few seconds.
set -eu
version=$1
overlay=${2:-}
[ "$(uname -sm)" = "Darwin arm64" ] || { echo "check-apple-silicon: not an Apple Silicon Mac" >&2; exit 1; }
smoke=$(cd "$(dirname "$0")" && pwd)/smoke.py
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# Keep failures to provision the runner or download assets outside the
# smoke-test verdict. A missing Chrome or network outage must not demote a release.
command -v python3 >/dev/null
if [ ! -x "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ] &&
   [ ! -x "/Applications/Chromium.app/Contents/MacOS/Chromium" ] &&
   [ ! -x "${PEACH_CHROMIUM:-}" ]; then
    echo "check-apple-silicon: Chrome is missing on this runner" >&2
    exit 1
fi
gh release download "v$version" --pattern peach --pattern peach-Darwin-arm64.tgz --dir "$work"
chmod +x "$work/peach"
export PEACH_URL="file://$work"

# The released loader still verifies the downloaded archive against its pinned SHA-256.
smoke() { python3 "$smoke" "$work/peach" "$version" ${overlay:+"$overlay"}; }
if smoke || smoke; then
    notes=$(gh release view "v$version" --json body --jq .body)
    gh release edit "v$version" --notes "$notes

Checked on Apple Silicon${overlay:+, without opening the overlay}."
else
    gh release edit "v$version" --prerelease
    echo "check-apple-silicon: v$version does not run here; it is no longer the latest release" >&2
    exit 1
fi
