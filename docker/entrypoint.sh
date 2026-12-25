#!/bin/sh
# Runtime Xvfb and window manager before native VisibleV8 V8 JS execution.
set -eu
export DISPLAY=:99
Xvfb :99 -screen 0 1920x1080x24 -nolisten tcp &
xvfb_pid=$!
sleep=1
while [ $sleep -le 50 ]; do
  if xdpyinfo -display :99 > /dev/null 2>&1; then
    break
  fi
  sleep 0.1
  sleep=$((sleep + 1))
done
xdpyinfo -display :99 > /dev/null
openbox &
openbox_pid=$!
cleanup() {
  kill "$openbox_pid" "$xvfb_pid" 2>/dev/null || true
}
trap cleanup EXIT INT TERM
exec python3 -m peach.native_container
