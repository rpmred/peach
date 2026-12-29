#!/usr/bin/env bash
set -euo pipefail

EMU_ENDPOINT="${EMU_ENDPOINT:-https://emu.devkeys.net}"
EMU_API_TOKEN="${EMU_API_TOKEN:-}"
APK="" TEST_APK="" API_LEVEL="35" DEVICE="pixel_8" DURATION_S="120" ACTIONS="instrumentation"
KEEP_ALIVE="" OUT_DIR="./emu-artifacts" POLL_INTERVAL="5" DRY_RUN="0"

usage() {
  cat <<'EOF'
Usage: emu-run.sh --apk <app.apk> [--test-apk <test.apk>] [--api-level 35]
                  [--device pixel_8] [--duration 120] [--actions instrumentation|launch|monkey]
                  [--keep-alive] [--out-dir ./emu-artifacts] [--dry-run]
Env: EMU_ENDPOINT (default https://emu.devkeys.net), EMU_API_TOKEN (required unless --dry-run)
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk) APK="$2"; shift 2 ;;
    --test-apk) TEST_APK="$2"; shift 2 ;;
    --api-level) API_LEVEL="$2"; shift 2 ;;
    --device) DEVICE="$2"; shift 2 ;;
    --duration) DURATION_S="$2"; shift 2 ;;
    --actions) ACTIONS="$2"; shift 2 ;;
    --keep-alive) KEEP_ALIVE="true"; shift ;;
    --out-dir) OUT_DIR="$2"; shift 2 ;;
    --poll-interval) POLL_INTERVAL="$2"; shift 2 ;;
    --dry-run) DRY_RUN="1"; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; usage >&2; exit 2 ;;
  esac
done

[[ -n "$APK" ]] || { echo "Error: --apk is required." >&2; exit 2; }
[[ -f "$APK" ]] || { echo "Error: APK not found: $APK" >&2; exit 2; }
[[ -z "$TEST_APK" || -f "$TEST_APK" ]] || { echo "Error: test APK not found: $TEST_APK" >&2; exit 2; }
case "$ACTIONS" in instrumentation|launch|monkey) ;; *) echo "Error: invalid --actions '$ACTIONS'" >&2; exit 2 ;; esac

ENDPOINT="${EMU_ENDPOINT%/}"
CURL_ARGS=( -sS -X POST "${ENDPOINT}/v1/runs"
  -F "apk=@${APK}" -F "api_level=${API_LEVEL}" -F "device=${DEVICE}"
  -F "duration_s=${DURATION_S}" -F "actions=${ACTIONS}" )
[[ -n "$TEST_APK" ]] && CURL_ARGS+=( -F "test_apk=@${TEST_APK}" )
[[ -n "$KEEP_ALIVE" ]] && CURL_ARGS+=( -F "keep_alive=true" )

if [[ "$DRY_RUN" == "1" ]]; then
  echo "DRY_RUN endpoint=${ENDPOINT}/v1/runs apk=${APK} test_apk=${TEST_APK:-none} api_level=${API_LEVEL} device=${DEVICE} duration_s=${DURATION_S} actions=${ACTIONS} keep_alive=${KEEP_ALIVE:-false} out_dir=${OUT_DIR}"
  exit 0
fi

[[ -n "$EMU_API_TOKEN" ]] || { echo "Error: EMU_API_TOKEN is unset; refusing to fabricate a run." >&2; exit 2; }

HOST="$(python3 -c 'import sys,urllib.parse; print(urllib.parse.urlsplit(sys.argv[1]).hostname or "")' "$ENDPOINT")"
if ! python3 -c 'import socket,sys; socket.getaddrinfo(sys.argv[1], None)' "$HOST" >/dev/null 2>&1; then
  echo "Error: cannot resolve EMU_ENDPOINT host '${HOST}' (${ENDPOINT})." >&2
  exit 3
fi

mkdir -p "$OUT_DIR"
RESP="$(curl --fail-with-body -H "Authorization: Bearer ${EMU_API_TOKEN}" "${CURL_ARGS[@]}")" || {
  echo "Error: POST ${ENDPOINT}/v1/runs failed." >&2; exit 4
}
RUN_ID="$(python3 -c 'import json,sys; d=json.loads(sys.argv[1]); print(d.get("id") or d.get("run_id") or "")' "$RESP")"
[[ -n "$RUN_ID" ]] || { echo "Error: server response missing run id: $RESP" >&2; exit 4; }
echo "Submitted run ${RUN_ID} to ${ENDPOINT}"

STATUS="" RUN_JSON=""
DEADLINE=$(( $(date +%s) + DURATION_S + 300 ))
while true; do
  RUN_JSON="$(curl -fsS -H "Authorization: Bearer ${EMU_API_TOKEN}" "${ENDPOINT}/v1/runs/${RUN_ID}")" || {
    echo "Error: GET ${ENDPOINT}/v1/runs/${RUN_ID} failed." >&2; exit 4
  }
  STATUS="$(python3 -c 'import json,sys; print(json.loads(sys.argv[1]).get("status",""))' "$RUN_JSON")"
  echo "Run ${RUN_ID} status=${STATUS}"
  case "$STATUS" in passed|crashed|anr|failed|timed_out) break ;; esac
  (( $(date +%s) < DEADLINE )) || { echo "Error: client poll timeout waiting for ${RUN_ID}." >&2; exit 5; }
  sleep "$POLL_INTERVAL"
done

printf '%s\n' "$RUN_JSON" > "${OUT_DIR}/run-${RUN_ID}.json"
dl() {
  local url="$1" dest="$2"
  [[ -n "$url" ]] || return 0
  curl -fsSL -H "Authorization: Bearer ${EMU_API_TOKEN}" "$url" -o "$dest" || echo "Warning: failed to download $url" >&2
}

VIDEO_URL="$(python3 -c 'import json,sys; print(json.loads(sys.argv[1]).get("video_url") or "")' "$RUN_JSON")"
LOGCAT_URL="$(python3 -c 'import json,sys; print(json.loads(sys.argv[1]).get("logcat_url") or "")' "$RUN_JSON")"
dl "$VIDEO_URL" "${OUT_DIR}/run-${RUN_ID}-video.mp4"
dl "$LOGCAT_URL" "${OUT_DIR}/run-${RUN_ID}-logcat.txt"

idx=0
while IFS= read -r trace_url; do
  [[ -n "$trace_url" ]] || continue
  idx=$((idx + 1))
  dl "$trace_url" "${OUT_DIR}/run-${RUN_ID}-crash-${idx}.txt"
done < <(python3 -c 'import json,sys
for c in json.loads(sys.argv[1]).get("crashes") or []:
  if isinstance(c, dict) and c.get("trace_url"): print(c["trace_url"])' "$RUN_JSON")

echo "Artifacts saved in ${OUT_DIR} (terminal status=${STATUS})"
[[ "$STATUS" == "passed" ]] || exit 1
