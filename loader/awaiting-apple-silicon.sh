#!/bin/sh
# Print "VERSION RUN" for the newest release if it is still a prerelease that passed on
# the other systems, where RUN is the release.yml run holding its archives. Else print nothing.
set -eu
release=$(gh release list --limit 100 --json tagName,isPrerelease --jq '
    map(select(.tagName | test("^v[0-9]+\\.[0-9]{2}$")))
    | max_by(.tagName[1:] | tonumber) // empty | select(.isPrerelease) | .tagName')
[ -n "$release" ] || exit 0
commit=$(gh release view "$release" --json targetCommitish --jq .targetCommitish)
run=$(gh run list --workflow release.yml --commit "$commit" --status success \
    --json databaseId --jq '.[0].databaseId // empty')
[ -z "$run" ] || echo "${release#v} $run"
