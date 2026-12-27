#!/bin/sh
# Check new releases on the owner's Apple Silicon Mac while nobody is using it.
#   idle-check.sh install    copy these scripts out of the repository and run them every 10 minutes
#   idle-check.sh uninstall  stop, and remove the copy
#   idle-check.sh run        what the installed copy does each time
# It opens no window: Chrome is headless and the overlay is left out. It asks GitHub for the
# latest release and accepts no work from it, so a pull request cannot run anything here.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
label=peach-idle-check
home="$HOME/Library/Application Support/$label"
plist="$HOME/Library/LaunchAgents/$label.plist"

case ${1:-} in
install)
    [ "$(uname -sm)" = "Darwin arm64" ] || { echo "idle-check: not an Apple Silicon Mac" >&2; exit 1; }
    repo=$(cd "$here" && gh repo view --json nameWithOwner --jq .nameWithOwner)
    path=$(dirname "$(command -v gh)"):$(dirname "$(command -v python3)"):/usr/bin:/bin:/usr/sbin:/sbin
    mkdir -p "$home" "$(dirname "$plist")"
    for script in idle-check.sh unchecked-apple-silicon.sh check-apple-silicon.sh smoke.py; do
        cp "$here/$script" "$home/$script"
    done
    cat >"$plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>Label</key><string>$label</string>
    <key>ProgramArguments</key>
    <array><string>/bin/sh</string><string>$home/idle-check.sh</string><string>run</string></array>
    <key>EnvironmentVariables</key>
    <dict>
        <key>GH_REPO</key><string>$repo</string>
        <key>PATH</key><string>$path</string>
    </dict>
    <key>StartInterval</key><integer>600</integer>
    <key>StandardOutPath</key><string>$home/log</string>
    <key>StandardErrorPath</key><string>$home/log</string>
</dict>
</plist>
PLIST
    launchctl bootout "gui/$(id -u)/$label" 2>/dev/null || true
    launchctl bootstrap "gui/$(id -u)" "$plist"
    echo "Installed. Log: $home/log"
    ;;
uninstall)
    launchctl bootout "gui/$(id -u)/$label" 2>/dev/null || true
    rm -rf "$plist" "$home"
    ;;
run)
    idle=$(ioreg -c IOHIDSystem -d 4 | awk '/"HIDIdleTime"/ { print int($NF / 1000000000); exit }')
    [ "${idle:-0}" -ge 600 ] || exit 0
    version=$("$here/unchecked-apple-silicon.sh")
    [ -n "$version" ] || exit 0
    # A failed check makes the release before it the latest again. Never go on to check that
    # one, or a fault on this Mac would take back every release in turn.
    tried=$(cat "$here/tried" 2>/dev/null || echo 0.00)
    [ "$(echo "$version" | tr -d .)" -gt "$(echo "$tried" | tr -d .)" ] || exit 0
    echo "$version" >"$here/tried"
    echo "$(date): checking v$version"
    "$here/check-apple-silicon.sh" "$version" --no-overlay
    ;;
*)
    echo "usage: idle-check.sh install | uninstall | run" >&2
    exit 2
    ;;
esac
