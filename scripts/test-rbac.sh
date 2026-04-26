#!/usr/bin/env bash
# scripts/test-rbac.sh
# End-to-end RBAC verification — tests all three roles against all endpoints.
# Run after the full stack is up: bash scripts/test-rbac.sh

set -euo pipefail

BASE_URL="${APP_URL:-http://localhost:8080}"
KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"
REALM="${KEYCLOAK_REALM:-demo-realm}"
CLIENT_ID="${KEYCLOAK_CLIENT_ID:-demo-client}"

GREEN='\033[0;32m'
RED='\033[0;31m'
CYAN='\033[0;36m'
NC='\033[0m'

pass() { echo -e "${GREEN}[PASS]${NC} $1"; }
fail() { echo -e "${RED}[FAIL]${NC} $1"; FAILURES=$((FAILURES+1)); }
section() { echo -e "\n${CYAN}── $1 ──${NC}"; }
FAILURES=0

get_token() {
  local user=$1 pass=$2
  curl -sf -X POST \
    "${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect/token" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -d "grant_type=password&client_id=${CLIENT_ID}&username=${user}&password=${pass}" \
    | grep -o '"access_token":"[^"]*"' | cut -d'"' -f4
}

check() {
  local desc=$1 expected=$2
  shift 2
  local actual
  actual=$(curl -so /dev/null -w "%{http_code}" "$@")
  if [ "$actual" = "$expected" ]; then
    pass "$desc → $actual"
  else
    fail "$desc → expected $expected, got $actual"
  fi
}

# ── Public endpoints (no token) ───────────────────────────────────────────
section "Public endpoints"
check "GET /api/v1/public/health  (no token)" "200" "${BASE_URL}/api/v1/public/health"
check "GET /api/v1/public/info    (no token)" "200" "${BASE_URL}/api/v1/public/info"
check "GET /api/v1/products       (no token)" "401" "${BASE_URL}/api/v1/products"

# ── Obtain tokens ─────────────────────────────────────────────────────────
section "Obtaining tokens"
ADMIN_TOKEN=$(get_token "alice-admin" "password")
[ -n "$ADMIN_TOKEN" ] && pass "alice-admin token obtained" || { fail "alice-admin token failed"; exit 1; }

MANAGER_TOKEN=$(get_token "bob-manager" "password")
[ -n "$MANAGER_TOKEN" ] && pass "bob-manager token obtained" || { fail "bob-manager token failed"; exit 1; }

USER_TOKEN=$(get_token "carol-user" "password")
[ -n "$USER_TOKEN" ] && pass "carol-user token obtained" || { fail "carol-user token failed"; exit 1; }

# ── carol-user (ROLE_user) ────────────────────────────────────────────────
section "carol-user (ROLE_user)"
check "GET  /api/v1/profile         → 200" "200" -H "Authorization: Bearer $USER_TOKEN" "${BASE_URL}/api/v1/profile"
check "GET  /api/v1/products        → 200" "200" -H "Authorization: Bearer $USER_TOKEN" "${BASE_URL}/api/v1/products"
check "GET  /api/v1/products/p-001  → 200" "200" -H "Authorization: Bearer $USER_TOKEN" "${BASE_URL}/api/v1/products/p-001"
check "POST /api/v1/products        → 403" "403" -X POST -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" -d '{"name":"x","category":"x","price":1,"active":true}' "${BASE_URL}/api/v1/products"
check "DELETE /api/v1/products/p-001→ 403" "403" -X DELETE -H "Authorization: Bearer $USER_TOKEN" "${BASE_URL}/api/v1/products/p-001"
check "GET  /api/v1/admin/dashboard → 403" "403" -H "Authorization: Bearer $USER_TOKEN" "${BASE_URL}/api/v1/admin/dashboard"

# ── bob-manager (ROLE_manager) ────────────────────────────────────────────
section "bob-manager (ROLE_manager)"
check "GET  /api/v1/products        → 200" "200" -H "Authorization: Bearer $MANAGER_TOKEN" "${BASE_URL}/api/v1/products"
check "POST /api/v1/products        → 201" "201" -X POST -H "Authorization: Bearer $MANAGER_TOKEN" \
  -H "Content-Type: application/json" -d '{"name":"New Book","category":"Books","price":39.99,"active":true}' "${BASE_URL}/api/v1/products"
check "DELETE /api/v1/products/p-001→ 403" "403" -X DELETE -H "Authorization: Bearer $MANAGER_TOKEN" "${BASE_URL}/api/v1/products/p-001"
check "GET  /api/v1/admin/dashboard → 403" "403" -H "Authorization: Bearer $MANAGER_TOKEN" "${BASE_URL}/api/v1/admin/dashboard"

# ── alice-admin (ROLE_admin) ──────────────────────────────────────────────
section "alice-admin (ROLE_admin)"
check "GET  /api/v1/products        → 200" "200" -H "Authorization: Bearer $ADMIN_TOKEN" "${BASE_URL}/api/v1/products"
check "POST /api/v1/products        → 201" "201" -X POST -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" -d '{"name":"Admin Book","category":"Books","price":49.99,"active":true}' "${BASE_URL}/api/v1/products"
check "DELETE /api/v1/products/p-003→ 200" "200" -X DELETE -H "Authorization: Bearer $ADMIN_TOKEN" "${BASE_URL}/api/v1/products/p-003"
check "GET  /api/v1/admin/dashboard → 200" "200" -H "Authorization: Bearer $ADMIN_TOKEN" "${BASE_URL}/api/v1/admin/dashboard"
check "GET  /api/v1/admin/token-inspect→200" "200" -H "Authorization: Bearer $ADMIN_TOKEN" "${BASE_URL}/api/v1/admin/token-inspect"

# ── Summary ───────────────────────────────────────────────────────────────
echo ""
if [ "$FAILURES" -eq 0 ]; then
  echo -e "${GREEN}All tests passed.${NC}"
else
  echo -e "${RED}${FAILURES} test(s) failed.${NC}"
  exit 1
fi
