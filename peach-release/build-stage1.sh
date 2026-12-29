#!/bin/sh
# Build dist/peach, the first stage, pinned to every dist/peach-*.tgz by SHA-256.
# Usage: build-stage1.sh VERSION OWNER/REPO
set -eu
cd "$(dirname "$0")/.."
digests=$(for asset in dist/peach-*.tgz; do
    name=${asset#dist/peach-}
    sum=$( (sha256sum || shasum -a 256) <"$asset" 2>/dev/null)
    printf '%s%s ' "${name%.tgz}" "${sum%% *}"
done)
sed "s/@VERSION@/$1/;s|@REPO@|$2|;s/@DIGESTS@/${digests% }/" peach-release/stage1.sh >dist/peach
chmod +x dist/peach
ls -l dist/peach
