#!/bin/sh
# Print the latest release's version if it has not yet been run on an Apple Silicon Mac.
# Else print nothing.
set -eu
release=$(gh release view --json tagName,body --jq '
    select(.body | contains("Checked on Apple Silicon") | not) | .tagName')
[ -z "$release" ] || echo "${release#v}"
