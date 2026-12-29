#!/usr/bin/env bash
# Print the version after the highest vN.NN tag on origin, counting up by 0.01.
# The project was at 0.1.0 before its first release, so the first release is 0.11.
set -euo pipefail
last=$(git ls-remote --tags --refs origin |
    sed -n 's|.*refs/tags/v\([0-9]*\)\.\([0-9][0-9]\)$|\1\2|p' | sort -n | tail -1)
next=$((10#${last:-10} + 1))
printf '%d.%02d\n' $((next / 100)) $((next % 100))
