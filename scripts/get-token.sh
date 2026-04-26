#!/usr/bin/env bash
# scripts/get-token.sh
# Obtains a JWT from Keycloak using the Resource Owner Password Grant.
# Usage: bash scripts/get-token.sh <username> <password>
# Examples:
#   bash scripts/get-token.sh alice-admin password
#   bash scripts/get-token.sh bob-manager password
#   bash scripts/get-token.sh carol-user password

set -euo pipefail

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"
REALM="${KEYCLOAK_REALM:-demo-realm}"
CLIENT_ID="${KEYCLOAK_CLIENT_ID:-demo-client}"

USERNAME="${1:-alice-admin}"
PASSWORD="${2:-password}"

echo "==> Requesting token for user: ${USERNAME}"

RESPONSE=$(curl -sf -X POST \
  "${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=${CLIENT_ID}" \
  -d "username=${USERNAME}" \
  -d "password=${PASSWORD}")

ACCESS_TOKEN=$(echo "$RESPONSE" | grep -o '"access_token":"[^"]*"' | cut -d'"' -f4)
EXPIRES_IN=$(echo "$RESPONSE"  | grep -o '"expires_in":[0-9]*'     | cut -d: -f2)

if [ -z "$ACCESS_TOKEN" ]; then
  echo "ERROR: Failed to obtain token. Check Keycloak is running and credentials are correct."
  echo "Response: $RESPONSE"
  exit 1
fi

echo ""
echo "Token (expires in ${EXPIRES_IN}s):"
echo ""
echo "${ACCESS_TOKEN}"
echo ""
echo "Export for use in subsequent curl calls:"
echo "  export TOKEN=${ACCESS_TOKEN}"
echo ""
echo "Example request:"
echo "  curl -H \"Authorization: Bearer \${TOKEN}\" http://localhost:8080/api/v1/profile"
