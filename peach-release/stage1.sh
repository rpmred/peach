#!/bin/sh
set -e
v=@VERSION@
p=`uname -sm|tr ' ' -`
d=${XDG_CACHE_HOME:-$HOME/.cache}/peach/$v
[ -d "$d" ]||{
n=$d.$$
trap 'rm -rf "$n"' 0
mkdir -p "$n"
curl -fL# "${PEACH_URL:-https://github.com/@REPO@/releases/download/v$v}/peach-$p.tgz" -o "$n/z"
h=`(sha256sum||shasum -a 256)<"$n/z" 2>/dev/null`
case ' @DIGESTS@ ' in *" $p${h%% *} "*);;*)echo peach: checksum mismatch>&2;exit 1;;esac
tar xzf "$n/z" -C "$n"
rm "$n/z"
mv "$n" "$d"
}
exec "$d/bin/python3" -Im peach.cli "$@"
