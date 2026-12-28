#!/usr/bin/env bash
# Inspect the actual ARM build on the Intel Mac before publication. This does
# not run the bundled Python or count as a native Apple Silicon smoke test.
set -euo pipefail
dist=${1:-dist}
archive=$dist/peach-Darwin-arm64.tgz
digest=$(shasum -a 256 <"$archive")
grep -Fq " Darwin-arm64${digest%% *} " "$dist/peach" || {
    echo 'Apple Silicon archive does not match the loader digest' >&2
    exit 1
}

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
tar -xzf "$archive" -C "$work"
cd "$work"
test -x bin/python3
lib=lib/python3.13
# The agent's JavaScript is built, not kept in the repository, so a build that skipped it must not ship.
for required in app/src/peach/{cli.py,companion.py,extension/manifest.json,extension/host.js} \
    app/src/peach/extension/{peach-agent,kotlin-kotlin-stdlib,kotlinx-serialization-kotlinx-serialization-json}.mjs \
    "$lib"/site-packages/{peach.pth,yaml/__init__.py,websockets/__init__.py} \
    "$lib"/lib-dynload/{_tkinter,_sqlite3}.*.so lib/tcl*/init.tcl lib/tk*/tk.tcl \
    lib/libtcl*.dylib; do
    if [[ ! -s "$required" ]]; then
        echo "Apple Silicon archive missing $required" >&2
        exit 1
    fi
done

# Check all extension modules, including the wheels installed on Linux.
find lib -type f \( -name '*.so' -o -name '*.dylib' \) -print >native-files
echo bin/python3 >>native-files
while IFS= read -r binary; do
    lipo "$binary" -verify_arch arm64 || {
        echo "No arm64 slice in $binary" >&2
        exit 1
    }
done <native-files
echo "Verified Apple Silicon archive checksum, payload and $(wc -l <native-files) Mach-O files."
