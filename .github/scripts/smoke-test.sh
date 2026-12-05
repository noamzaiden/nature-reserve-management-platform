#!/usr/bin/env bash
# Checks that the packaged system started by docker compose works end to end:
# the API is ready, the dashboard loads, and the admin can sign in through the dashboard.
# Run it from the repository root after `docker compose up -d --wait`.
set -euo pipefail

WEB_URL="${WEB_URL:-http://localhost:5173}"
API_URL="${API_URL:-http://localhost:8080}"
ADMIN_EMAIL="admin@reserve.local"
EXPECTED_RESERVES=30

fail() {
    echo "FAIL: $1" >&2
    exit 1
}

# the admin password comes from the environment, or from the .env file docker compose reads
if [ -z "${ADMIN_BOOTSTRAP_PASSWORD:-}" ] && [ -f .env ]; then
    ADMIN_BOOTSTRAP_PASSWORD=$(grep '^ADMIN_BOOTSTRAP_PASSWORD=' .env | cut -d= -f2-)
fi
[ -n "${ADMIN_BOOTSTRAP_PASSWORD:-}" ] || fail "ADMIN_BOOTSTRAP_PASSWORD is not set"

echo "Checking that the API is ready..."
health=$(curl -fsS "$API_URL/actuator/health/readiness") || fail "the API did not answer"
echo "$health" | grep -q '"status":"UP"' || fail "the API is not ready: $health"

echo "Checking that the dashboard loads..."
page=$(curl -fsS "$WEB_URL/") || fail "the dashboard did not answer"
echo "$page" | grep -q '<div id="root">' || fail "the dashboard page is missing the app root"

echo "Signing in as the admin through the dashboard..."
login=$(curl -fsS -X POST "$WEB_URL/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_BOOTSTRAP_PASSWORD\"}") || fail "the admin sign-in was rejected"
token=$(echo "$login" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
[ -n "$token" ] || fail "the sign-in answer has no token"

echo "Loading the reserve catalog from the database as the admin..."
reserves=$(curl -fsS "$WEB_URL/api/admin/reserves" -H "Authorization: Bearer $token") || fail "the admin reserve list did not load"
count=$(echo "$reserves" | grep -o '"displayName":' | wc -l | tr -d ' ')
[ "$count" -eq "$EXPECTED_RESERVES" ] || fail "expected $EXPECTED_RESERVES reserves, got $count"

echo "Smoke test passed."
