#!/usr/bin/env bash
# Invoked only for a failed check-apple-silicon workflow on main. A user
# cancellation, a smoke failure or a job which started must never be retried here.
set -euo pipefail
run=$1
attempt=$2
sha=$3
jobs=$(gh api "repos/$GH_REPO/actions/runs/$run/attempts/$attempt/jobs")
dropped=$(jq -r '
    [.jobs[] | select(.name == "check")] as $checks |
    ($checks | length == 1) and
    ($checks[0] | .conclusion == "cancelled" and (.steps | length == 0)
     and (.runner_name // "") == "") and
    all(.jobs[]; .conclusion != "failure")
' <<<"$jobs")
if [[ "$dropped" != true ]]; then
    echo "No unassigned Apple Silicon job to retry."
    exit 0
fi
if [[ "$attempt" -ge 5 ]]; then
    echo "::warning::No Apple Silicon runner after five attempts. Native verification is pending."
    exit 0
fi
if [[ "$(gh api "repos/$GH_REPO/commits/main" --jq .sha)" != "$sha" ]]; then
    echo "A newer main commit supersedes this check."
    exit 0
fi
# Re-run find too, so another check or a manual verification is respected.
gh run rerun "$run"
