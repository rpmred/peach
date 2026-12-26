#!/bin/sh
# Build dist/peach-PLATFORM.tgz: a relocatable Python with Tk, peach and its locked
# dependencies. Usage: build-stage2.sh VERSION [PLATFORM], where PLATFORM is what
# `uname -sm | tr ' ' -` prints on the machine that will run it (default: this one).
# Nothing built here is executed, so any machine can build for any platform.
set -eu
version=$1
platform=${2:-$(uname -sm | tr ' ' -)}
case $platform in
Darwin-arm64) python=macos-aarch64-none target=aarch64-apple-darwin ;;
Darwin-x86_64) python=macos-x86_64-none target=x86_64-apple-darwin ;;
Linux-x86_64) python=linux-x86_64-gnu target=x86_64-unknown-linux-gnu ;;
Linux-aarch64) python=linux-aarch64-gnu target=aarch64-unknown-linux-gnu ;;
*) echo "build-stage2: unsupported platform $platform" >&2 && exit 1 ;;
esac
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

uv python install --no-bin --install-dir "$work/python" "cpython-3.13.18-$python"
cp -R "$work/python/cpython-3.13.18-$python" "$work/stage2"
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
# The interpreter is linked statically, so the shared libpython beside it is a second copy
# that nothing loads. Tcl's itcl and thread packages and the pip, idle, pydoc and config
# scripts are not used either. smoke.py runs what is left on every platform.
rm -rf "$work/stage2"/lib/libpython3* "$work/stage2/lib/pkgconfig" "$work/stage2"/lib/itcl* \
    "$work/stage2"/lib/thread* "$work/stage2"/bin/*-config "$work/stage2"/bin/pip* \
    "$work/stage2"/bin/idle* "$work/stage2"/bin/pydoc*
uv pip install --managed-python --python-version 3.13 --python-platform "$target" \
    --only-binary :all: --target "$lib/site-packages" -r requirements.lock
echo ../../../app/src >"$lib/site-packages/peach.pth"
find "$work/stage2" -name __pycache__ -type d -prune -exec rm -rf {} +

mkdir -p dist
asset=dist/peach-$platform.tgz
tar -C "$work/stage2" -czf "$asset" .
ls -l "$asset"
