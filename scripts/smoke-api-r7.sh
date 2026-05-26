#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
USERNAME="${USERNAME:-admin}"
PASSWORD="${PASSWORD:-admin123}"
OUT_FILE="${1:-/Users/liuyibin/project/promanage-backend/docs/testing/evidence/api-smoke-r7-2026-05-25.txt}"

mkdir -p "$(dirname "$OUT_FILE")"

login_resp="$(curl -sS -X POST "${BASE_URL}/api/v1/auth/login" \
  -H 'Content-Type: application/json' \
  -d "{\"username\":\"${USERNAME}\",\"password\":\"${PASSWORD}\"}")"

token="$(printf '%s' "$login_resp" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
if [[ -z "$token" ]]; then
  {
    echo "SMOKE_API_R7"
    echo "BASE_URL=${BASE_URL}"
    echo "LOGIN_FAILED"
    echo "$login_resp"
  } >"$OUT_FILE"
  echo "Login failed, see ${OUT_FILE}"
  exit 1
fi

request() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local tmp
  local code
  tmp="$(mktemp)"
  if [[ -n "$body" ]]; then
    code="$(curl -sS -o "$tmp" -w "%{http_code}" -X "$method" "${BASE_URL}${path}" \
      -H "Authorization: Bearer ${token}" \
      -H 'Content-Type: application/json' \
      -d "$body")"
  else
    code="$(curl -sS -o "$tmp" -w "%{http_code}" -X "$method" "${BASE_URL}${path}" \
      -H "Authorization: Bearer ${token}")"
  fi
  local msg
  msg="$(tr '\n' ' ' < "$tmp" | sed 's/[[:space:]]\+/ /g' | cut -c1-220)"
  printf "%-6s %-58s HTTP=%-3s BODY=%s\n" "$method" "$path" "$code" "$msg"
  rm -f "$tmp"
}

{
  echo "SMOKE_API_R7"
  echo "TIMESTAMP=$(date '+%Y-%m-%d %H:%M:%S %z')"
  echo "BASE_URL=${BASE_URL}"
  echo "USER=${USERNAME}"
  echo
  request "GET" "/actuator/health"
  request "GET" "/api/v1/auth/me"
  request "GET" "/api/v1/auth/permissions"
  request "GET" "/api/v1/projects?page=1&pageSize=10"
  request "GET" "/api/v1/projects/1"
  request "GET" "/api/v1/projects/1/statistics"
  request "GET" "/api/v1/documents?page=1&pageSize=10"
  request "GET" "/api/v1/tasks?page=1&pageSize=10"
  request "GET" "/api/v1/change-requests?page=1&pageSize=10"
  request "GET" "/api/v1/change-requests/statistics"
  request "GET" "/api/v1/notifications?page=1&pageSize=10"
  request "GET" "/api/v1/notifications/unread-count"
  request "GET" "/api/v1/notifications/settings"
  request "GET" "/api/v1/notifications/rules"
  request "GET" "/api/v1/feed?page=1&pageSize=10"
  request "GET" "/api/v1/admin/roles"
  request "GET" "/api/v1/admin/policies"
  request "GET" "/api/v1/admin/audit-logs?page=1&pageSize=10"
  request "GET" "/api/v1/inbox/items?page=1&pageSize=10"
  request "GET" "/api/v1/inbox/approvals?page=1&pageSize=10"
  request "GET" "/api/v1/dashboard/exec/portfolio"
  request "GET" "/api/v1/dashboard/dev/task-flow"
  request "GET" "/api/v1/dashboard/pm/feedback-aggregate"
  request "GET" "/api/v1/dashboard/qa/lab"
  request "GET" "/api/v1/dashboard/ext-vendor/scope"
  request "GET" "/api/v1/dashboard/ext-auditor/timeline"
  request "GET" "/api/v1/dashboard/ext-customer/health"
  request "GET" "/api/v1/workspaces"
  request "GET" "/api/v1/workspaces/1"
  request "GET" "/api/v1/workspaces/personalized-cards?role=ROLE_DEVELOPER"
  request "POST" "/api/v1/workspaces/personalized-cards/order?role=ROLE_DEVELOPER" '{"cardIds":["dev-tasks","dev-bugs"]}'
  request "GET" "/api/v1/search?keyword=demo&page=1&pageSize=10"
  request "GET" "/api/v1/search/suggestions?keyword=demo"
} >"$OUT_FILE"

echo "Wrote smoke report: $OUT_FILE"
