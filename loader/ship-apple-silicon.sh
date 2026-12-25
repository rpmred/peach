#!/bin/sh
# Run a prerelease's Apple Silicon archive on this Mac, upload it, run what GitHub then
# serves, and mark the release as latest. Usage: ship-apple-silicon.sh VERSION RUN, as
# printed by awaiting-apple-silicon.sh. Needs an Apple Silicon Mac with Chrome, and gh.
set -eu
version=$1 run=$2
[ "$(uname -sm)" = "Darwin arm64" ] || { echo "ship-apple-silicon: not an Apple Silicon Mac" >&2; exit 1; }
smoke=$(cd "$(dirname "$0")" && pwd)/smoke.py
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# The first stage pins the archive's SHA-256, so running it also checks the two belong together.
gh release download "v$version" --pattern peach --dir "$work"
gh run download "$run" --name release --dir "$work/dist"
chmod +x "$work/peach"
PEACH_URL="file://$work/dist" python3 "$smoke" "$work/peach" "$version"

gh release upload "v$version" "$work/dist/peach-Darwin-arm64.tgz" --clobber
python3 "$smoke" "$work/peach" "$version"
gh release edit "v$version" --prerelease=false --latest
