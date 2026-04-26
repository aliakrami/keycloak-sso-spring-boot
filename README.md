# keycloak-sso-spring-boot

A Spring Boot REST API secured with **Keycloak** as the identity provider. Demonstrates OAuth2 Resource Server configuration, JWT validation, role-based access control (RBAC) with `@PreAuthorize`, and a fully pre-configured Docker Compose stack with three test users across three roles — ready to run in under two minutes.

Built as a focused reference for backend engineers integrating Keycloak into microservice platforms. The patterns here reflect real SSO and IAM implementations in enterprise and banking systems.

---

## Table of Contents

- [What This Demonstrates](#what-this-demonstrates)
- [Architecture](#architecture)
- [The Three Roles](#the-three-roles)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Test Users & Tokens](#test-users--tokens)
- [API Reference & RBAC Matrix](#api-reference--rbac-matrix)
- [How JWT Validation Works](#how-jwt-validation-works)
- [How Role Extraction Works](#how-role-extraction-works)
- [Running Tests](#running-tests)
- [RBAC Verification Script](#rbac-verification-script)
- [Configuration Reference](#configuration-reference)
- [Production Considerations](#production-considerations)
- [Extending This Example](#extending-this-example)

---

## What This Demonstrates

| Concept | Implementation |
|---|---|
| OAuth2 Resource Server | `spring-boot-starter-oauth2-resource-server` |
| JWT signature validation | Keycloak JWKS endpoint (`/realms/{realm}/protocol/openid-connect/certs`) |
| Issuer verification | `issuer-uri` matched against JWT `iss` claim |
| Role extraction from Keycloak JWT | `KeycloakJwtAuthConverter` reads `realm_access.roles` |
| URL-level access control | `SecurityConfig` — `authorizeHttpRequests()` |
| Method-level RBAC | `@PreAuthorize("hasRole('admin')")` on controller methods |
| Current user injection | `@CurrentUser Jwt jwt` custom annotation |
| Pre-configured Keycloak | Realm JSON auto-imported on container startup |
| Tests without Keycloak | `jwt()` MockMvc post-processor — no server needed |

---

## Architecture

```
  Client (curl / Postman)
        │
        │  1. POST /realms/demo-realm/protocol/openid-connect/token
        │     grant_type=password, username, password
        │
        ▼
  ┌─────────────────────────────────┐
  │         Keycloak :8180          │
  │  realm: demo-realm              │
  │  client: demo-client            │
  │  users: alice, bob, carol       │
  └──────────────┬──────────────────┘
                 │  2. Returns JWT
                 │     {
                 │       "realm_access": {
                 │         "roles": ["admin", "manager", "user"]
                 │       },
                 │       "preferred_username": "alice-admin",
                 │       "exp": 1234567890
                 │     }
                 ▼
  Client sends: Authorization: Bearer <JWT>
        │
        ▼
  ┌─────────────────────────────────────────────────────┐
  │         Spring Boot Service :8080                   │
  │                                                     │
  │  SecurityFilterChain                                │
  │    │                                                │
  │    ├── JWT signature verified via Keycloak JWKS     │
  │    ├── Issuer (iss) claim validated                  │
  │    ├── Expiry (exp) claim validated                  │
  │    └── KeycloakJwtAuthConverter                     │
  │             reads realm_access.roles                │
  │             maps → ROLE_admin, ROLE_manager, etc.   │
  │                                                     │
  │  @PreAuthorize("hasRole('admin')")                  │
  │    → enforced at method level                       │
  │                                                     │
  │  Controllers:                                       │
  │    /api/v1/public/**    → no auth                   │
  │    /api/v1/profile      → any authenticated user    │
  │    /api/v1/products     → role-based (see matrix)   │
  │    /api/v1/admin/**     → admin only                │
  └─────────────────────────────────────────────────────┘
```

---

## The Three Roles

| Role | User | Password | Can do |
|---|---|---|---|
| `admin` | `alice-admin` | `password` | Everything — read, write, delete, admin dashboard |
| `manager` | `bob-manager` | `password` | Read and write — cannot delete or access admin |
| `user` | `carol-user` | `password` | Read only — cannot write, delete, or access admin |

---

## Tech Stack

| Component | Version | Role |
|---|---|---|
| Spring Boot | 3.2.4 | Application framework |
| `spring-boot-starter-oauth2-resource-server` | managed | JWT validation |
| `spring-boot-starter-security` | managed | Security filter chain, `@PreAuthorize` |
| Keycloak | 23.0 | Identity provider — issues and signs JWTs |
| Lombok | — | Boilerplate reduction |
| `spring-security-test` | managed | `jwt()` MockMvc post-processor for tests |

---

## Project Structure

```
keycloak-sso-spring-boot/
├── src/main/java/ir/aliakrami/sso/
│   ├── KeycloakSsoApplication.java
│   ├── config/
│   │   └── SecurityConfig.java             ← OAuth2 resource server + URL rules
│   ├── security/
│   │   ├── KeycloakJwtAuthConverter.java   ← Extracts realm roles from JWT
│   │   └── CurrentUser.java               ← @CurrentUser convenience annotation
│   ├── controller/
│   │   ├── PublicController.java           ← No auth required
│   │   ├── ProfileController.java          ← Any authenticated user
│   │   ├── ProductController.java          ← Role-based (user/manager/admin)
│   │   ├── AdminController.java            ← Admin only (@PreAuthorize class-level)
│   │   └── GlobalExceptionHandler.java
│   ├── service/
│   │   └── ProductService.java             ← In-memory product store
│   └── model/
│       ├── Product.java
│       └── UserProfile.java
├── src/main/resources/
│   └── application.yml                     ← JWKS URI, issuer-uri, role names
├── src/test/java/ir/aliakrami/sso/
│   └── SecurityIntegrationTest.java        ← MockMvc tests with mock JWTs
├── keycloak/
│   └── realms/
│       └── demo-realm.json                 ← Realm auto-imported by Keycloak
├── scripts/
│   ├── get-token.sh                        ← Get a JWT from Keycloak
│   └── test-rbac.sh                        ← End-to-end RBAC verification
├── docker-compose.yml                      ← Keycloak + Spring Boot app
├── Dockerfile
└── README.md
```

---

## Getting Started

### Prerequisites

- Java 17+ and Maven 3.8+
- Docker + Docker Compose
- `curl` + `bash` (for token helper scripts)

### Option A — Full stack with Docker Compose (recommended)

```bash
git clone https://github.com/aliakrami/keycloak-sso-spring-boot.git
cd keycloak-sso-spring-boot

# Build the app image and start everything
docker compose up --build
```

Docker Compose will:
1. Start Keycloak and auto-import `demo-realm.json` (realm, client, 3 users)
2. Wait for Keycloak to be healthy
3. Start the Spring Boot app pointing at Keycloak

**Keycloak Admin Console:** [http://localhost:8180](http://localhost:8180) — login: `admin` / `admin`

### Option B — Run locally against Docker Keycloak

```bash
# Start only Keycloak
docker compose up keycloak

# Run the app locally (Keycloak defaults already in application.yml)
./mvnw spring-boot:run
```

### Verify everything is up

```bash
# Public endpoint — no token
curl http://localhost:8080/api/v1/public/health

# Protected endpoint — no token → 401
curl http://localhost:8080/api/v1/products
```

---

## Test Users & Tokens

### Get a token

```bash
bash scripts/get-token.sh alice-admin password
bash scripts/get-token.sh bob-manager password
bash scripts/get-token.sh carol-user  password
```

Or manually with curl:

```bash
curl -s -X POST \
  http://localhost:8180/realms/demo-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&client_id=demo-client&username=alice-admin&password=password" \
  | jq -r .access_token
```

### Export for reuse

```bash
export TOKEN=$(bash scripts/get-token.sh alice-admin password | grep "^eyJ" | head -1)
```

### Use the token

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/profile
```

### Decode a token (without a library)

```bash
# The JWT payload is base64-encoded — decode it to inspect claims
echo $TOKEN | cut -d'.' -f2 | base64 -d 2>/dev/null | jq .
```

You will see Keycloak's realm roles at:
```json
{
  "realm_access": {
    "roles": ["admin", "manager", "user", "default-roles-demo-realm"]
  },
  "preferred_username": "alice-admin"
}
```

---

## API Reference & RBAC Matrix

### Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/public/health` | Health check |
| `GET` | `/api/v1/public/info` | Service info |
| `GET` | `/api/v1/profile` | Current user's profile from JWT |
| `GET` | `/api/v1/profile/token` | Raw JWT claims (debugging) |
| `GET` | `/api/v1/products` | List all products |
| `GET` | `/api/v1/products/{id}` | Get a product |
| `POST` | `/api/v1/products` | Create a product |
| `PUT` | `/api/v1/products/{id}` | Update a product |
| `DELETE` | `/api/v1/products/{id}` | Delete a product |
| `GET` | `/api/v1/admin/dashboard` | Admin dashboard |
| `GET` | `/api/v1/admin/token-inspect` | Full JWT claims inspection |

### RBAC matrix

| Endpoint | No token | `user` | `manager` | `admin` |
|---|---|---|---|---|
| `GET /public/**` | ✅ | ✅ | ✅ | ✅ |
| `GET /profile` | 401 | ✅ | ✅ | ✅ |
| `GET /products` | 401 | ✅ | ✅ | ✅ |
| `POST /products` | 401 | 403 | ✅ | ✅ |
| `PUT /products/{id}` | 401 | 403 | ✅ | ✅ |
| `DELETE /products/{id}` | 401 | 403 | 403 | ✅ |
| `GET /admin/**` | 401 | 403 | 403 | ✅ |

---

## How JWT Validation Works

When a request arrives with `Authorization: Bearer <token>`, Spring Security:

1. Fetches Keycloak's public keys from the **JWKS endpoint**:
   ```
   GET http://localhost:8180/realms/demo-realm/protocol/openid-connect/certs
   ```
   Keys are cached — Keycloak is not called on every request.

2. **Verifies the signature** using the matching public key.

3. **Validates standard claims**: `exp` (not expired), `iss` (matches configured issuer-uri), `aud` (if configured).

4. If validation passes, the JWT is passed to `KeycloakJwtAuthConverter` to extract roles.

If any step fails, Spring Security returns `401 Unauthorized` automatically — no custom code needed.

---

## How Role Extraction Works

Keycloak embeds realm roles in the JWT under `realm_access.roles`. Spring Security's default converter does **not** read this claim — it only reads the `scope` field.

`KeycloakJwtAuthConverter` bridges this gap:

```
JWT claim:                           Spring Security:
realm_access.roles = ["admin"]  →   GrantedAuthority("ROLE_admin")
realm_access.roles = ["manager"] →  GrantedAuthority("ROLE_manager")
realm_access.roles = ["user"]    →  GrantedAuthority("ROLE_user")
```

This mapping makes `@PreAuthorize("hasRole('admin')")` work as expected.

Keycloak internal roles (`offline_access`, `uma_authorization`, `default-roles-*`) are filtered out and not mapped to Spring authorities.

---

## Running Tests

The test suite uses Spring Security's `jwt()` MockMvc post-processor to build mock JWTs with specific claims and authorities. **No running Keycloak instance is needed.**

```bash
./mvnw test
```

Tests cover:
- Public endpoints accessible without a token
- Protected endpoints return `401` without a token
- `user` role can read but not write or delete
- `manager` role can read and write but not delete
- `admin` role has full access
- Profile endpoint returns correct JWT claims
- Admin dashboard returns `403` for non-admin roles

---

## RBAC Verification Script

Runs all three users against all endpoints and prints a PASS/FAIL table:

```bash
# Requires the full stack to be running
bash scripts/test-rbac.sh
```

Expected output:
```
── Public endpoints ──
[PASS] GET /api/v1/public/health  (no token) → 200
[PASS] GET /api/v1/public/info    (no token) → 200
[PASS] GET /api/v1/products       (no token) → 401

── carol-user (ROLE_user) ──
[PASS] GET  /api/v1/profile         → 200
[PASS] GET  /api/v1/products        → 200
[PASS] POST /api/v1/products        → 403
[PASS] DELETE /api/v1/products/p-001→ 403
[PASS] GET  /api/v1/admin/dashboard → 403

── bob-manager (ROLE_manager) ──
[PASS] POST /api/v1/products        → 201
[PASS] DELETE /api/v1/products/p-001→ 403
...

── alice-admin (ROLE_admin) ──
[PASS] DELETE /api/v1/products/p-003→ 200
[PASS] GET  /api/v1/admin/dashboard → 200
...

All tests passed.
```

---

## Configuration Reference

| Property | Default | Description |
|---|---|---|
| `KEYCLOAK_URL` | `http://localhost:8180` | Keycloak base URL |
| `KEYCLOAK_REALM` | `demo-realm` | Realm name |
| `KEYCLOAK_CLIENT_ID` | `demo-client` | Client ID for token requests |

The JWKS URI and issuer URI are derived from `KEYCLOAK_URL` and `KEYCLOAK_REALM` automatically in `application.yml`.

---

## Production Considerations

**Use a confidential client**: The example uses a `publicClient: true` for simplicity. In production, use a confidential client with a client secret and the `client_credentials` grant for service-to-service calls.

**Token expiry**: The demo realm sets `accessTokenLifespan: 300` (5 minutes). Shorten this in production and implement refresh token handling on the client side.

**HTTPS**: Always run Keycloak and your service behind HTTPS in production. The `sslRequired: external` setting in the realm JSON enforces this for non-localhost traffic.

**JWKS caching**: Spring Security caches Keycloak's public keys. If you rotate keys in Keycloak, the cache refreshes automatically on the next validation failure — no restart needed.

**Horizontal scaling**: Since JWT validation is stateless (no session, no DB lookup), the Spring Boot service scales horizontally with no additional configuration.

**Role granularity**: For finer control, use Keycloak **client roles** (scoped to a specific client) instead of realm roles. Update `KeycloakJwtAuthConverter` to also read `resource_access.<client-id>.roles`.

---

## Extending This Example

| Goal | What to add |
|---|---|
| Client roles (per-service) | Extend `KeycloakJwtAuthConverter` to read `resource_access.<clientId>.roles` |
| Refresh tokens | Add `/auth/refresh` endpoint using Keycloak's `refresh_token` grant |
| Logout / token revocation | Call Keycloak's `/logout` endpoint and clear local session |
| Social login | Add Google/GitHub as Identity Providers in the Keycloak realm |
| User registration | Enable `registrationAllowed: true` in `demo-realm.json` |
| Database users | Replace in-memory `ProductService` with Spring Data JPA |

---

## Related Projects

- [order-service](https://github.com/aliakrami/order-service) — Spring Boot microservice skeleton with Kafka integration
- [kafka-dead-letter-retry](https://github.com/aliakrami/kafka-dead-letter-retry) — Production-grade Kafka retry and dead-letter handling
- [apisix-gateway-example](https://github.com/aliakrami/apisix-gateway-example) — API gateway with Keycloak JWT validation at the gateway layer

---

## Author

**Ali Akrami** — Senior Backend Engineer specializing in Java, microservices, distributed systems, and cloud-native architecture.

[LinkedIn](https://linkedin.com/in/aliakrami)
