#!/usr/bin/env bash
# Post-deploy smoke test (cicd-pipeline.md, Merge to main step 3 and Production step 2):
# sign in, send one message, check the reply, sign out. Fails the job on any unexpected status.
# Usage: SMOKE_USERNAME=... SMOKE_PASSWORD=... scripts/smoke.sh https://host
set -euo pipefail

base="${1:?usage: smoke.sh <base-url>}"
: "${SMOKE_USERNAME:?SMOKE_USERNAME must come from the CI secret store}"
: "${SMOKE_PASSWORD:?SMOKE_PASSWORD must come from the CI secret store}"

# Never echo credentials or tokens; only status codes and field names are printed.
login=$(curl -fsS -X POST "$base/api/v1/login" \
  -H 'Content-Type: application/json' \
  -d "$(jq -cn --arg u "$SMOKE_USERNAME" --arg p "$SMOKE_PASSWORD" '{username:$u,password:$p}')")
token=$(printf '%s' "$login" | jq -r '.token')
[ -n "$token" ] && [ "$token" != "null" ] || { echo "login returned no token"; exit 1; }
echo "sign-in: ok"

reply_file=$(mktemp)
trap 'rm -f "$reply_file"' EXIT
reply_status=$(curl -sS -o "$reply_file" -w '%{http_code}' -X POST "$base/api/v1/chat/messages" \
  -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
  -d '{"message":"Smoke test: hello"}')
[ "$reply_status" = "200" ] || { echo "chat returned $reply_status"; exit 1; }
jq -e '.reply | length > 0' "$reply_file" > /dev/null || { echo "chat reply is empty"; exit 1; }
echo "chat: ok"

# Sign-out answers 204 No Content (AuthController.logout).
logout_status=$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$base/api/v1/logout" \
  -H "Authorization: Bearer $token")
[ "$logout_status" = "204" ] || { echo "logout returned $logout_status"; exit 1; }
echo "sign-out: ok"
