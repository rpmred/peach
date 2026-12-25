#!/bin/sh
# Build dist/peach-<system>-<machine>.tgz: a relocatable Python with Tk, peach and its
# locked dependencies, for the machine this runs on. Usage: build-stage2.sh VERSION
set -eu
version=$1
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

uv python install --no-bin --install-dir "$work/python" 3.13.18
cp -R "$(find "$work/python" -maxdepth 1 -type d -name 'cpython-3.13.18-*')" "$work/stage2"
lib=$work/stage2/lib/python3.13

# Keep peach in its repository layout: the lab pages are found relative to src/peach.
app=$work/stage2/app
mkdir -p "$app/src" "$app/tests/fixtures"
cp -R src/peach "$app/src/peach"
cp -R lab "$app/lab"
cp -R tests/fixtures/lab_inband_tamper "$app/tests/fixtures/"
sed "s/^__version__ = .*/__version__ = \"$version\"/" src/peach/__init__.py >"$app/src/peach/__init__.py"

rm -rf "$lib/site-packages" "$lib/test" "$lib/idlelib" "$lib/ensurepip" "$lib/turtledemo" \
    "$lib/pydoc_data" "$lib"/config-3.13* "$work/stage2/include" "$work/stage2/share"
uv pip install --python "$work/stage2/bin/python3" --target "$lib/site-packages" -r requirements.lock
echo ../../../../app/src >"$lib/site-packages/peach.pth"
find "$work/stage2" -name __pycache__ -type d -prune -exec rm -rf {} +

mkdir -p dist
asset=dist/peach-$(uname -sm | tr ' ' -).tgz
tar -C "$work/stage2" -czf "$asset" .
ls -l "$asset"
