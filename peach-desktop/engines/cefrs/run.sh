#!/bin/sh
# Ask the engine several times and say how many passed. One pass proves little: see ../README.md.
# Arguments are passed on to the program, and so to Chromium.
here=$(cd "$(dirname "$0")" && pwd)
program="$here/target/debug/peach-engine-cefrs"
# Windows reads this file next to the program. cef-rs's bundler writes the same one.
[ -f "$program.exe" ] && cp "$here/peach-engine-cefrs.exe.manifest" "$here/target/debug/"
# cef-rs's build script puts the engine's files next to the program.
export LD_LIBRARY_PATH="$here/target/debug${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
passed=0
asked=0
for press in ${PEACH_PRESSES:-host devtools}; do
  for turn in 1 2 3; do
    asked=$((asked + 1))
    echo "RUN $asked: press through $press"
    if PEACH_PRESS=$press "$program" "$@"; then passed=$((passed + 1)); fi
  done
done
echo "RUNS PASSED $passed of $asked"
[ "$passed" = "$asked" ]
