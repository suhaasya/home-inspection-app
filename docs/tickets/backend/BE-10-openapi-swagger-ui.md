# BE-10: OpenAPI 3 Spec & Swagger UI

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [API-DESIGN.md](../../API-DESIGN.md) | [feature-0-scaffolding.md](../../features/feature-0-scaffolding.md)
- **Dependencies:** `BE-09`
- **Status:** `DONE`

## Goal

Expose an auto-generated **OpenAPI 3** document and **Swagger UI** for all `/v1` REST endpoints so mobile engineers, QA, and partners can explore and try the API without reading controller source. Docs must reflect Stripe-style conventions (JWT auth, `Idempotency-Key`, `expand[]`, cursor lists) and stay **off in production** unless explicitly enabled.

## Scope & Implementation Tasks

- [x] **Dependency:** `org.springdoc:springdoc-openapi-starter-webmvc-ui` (Spring Boot 3–compatible).
- [x] **Configuration (`app.openapi.enabled`, env `APP_OPENAPI_ENABLED`):**
  - Default **enabled** for local dev; document **disabled** on Railway unless intentionally turned on.
  - Mirror flag to `springdoc.api-docs.enabled` and `springdoc.swagger-ui.enabled`.
- [x] **`OpenApiConfig` (`common/openapi/`):**
  - API title, version `v1`, description linking Stripe parity (`snake_case`, ULIDs, errors).
  - Global **HTTP Bearer JWT** scheme (`access_token` from `POST /v1/auth/login`).
  - `OperationCustomizer` adding optional `Idempotency-Key` header on every `POST` operation.
  - `@SecurityRequirements` on unauthenticated routes: `GET /v1/health`, `POST /v1/auth/login`, `POST /v1/auth/refresh`.
- [x] **Security:** When OpenAPI is enabled, permit unauthenticated access to `/v3/api-docs`, `/v3/api-docs/**`, `/swagger-ui.html`, and `/swagger-ui/**` (Swagger UI still sends Bearer token on “Try it out” after Authorize).
- [x] **URLs:**
  - JSON: `GET /v3/api-docs`
  - UI: `GET /swagger-ui/index.html` (shortcut `/swagger-ui.html`)
- [x] **Tests:** Integration test asserting OpenAPI JSON contains core paths (`/v1/health`, `/v1/auth/login`, `/v1/inspections`) and `bearerAuth` scheme; Swagger UI index returns `200`.
- [x] **Release docs:** `docs/RELEASE.md` — set `APP_OPENAPI_ENABLED=false` in production.

## Acceptance Criteria

- [x] With `APP_OPENAPI_ENABLED=true` (default local), browser opens Swagger UI and lists all controllers under `/v1`.
- [x] User can Authorize with JWT and successfully call a protected endpoint (e.g. `GET /v1/inspections`).
- [x] `POST` operations show optional `Idempotency-Key` in the OpenAPI operation parameters.
- [x] `./mvnw verify` passes including OpenAPI integration tests.
- [x] Production deploy guidance keeps OpenAPI disabled by default.

## Out of Scope

- Hand-maintained `openapi.yaml` checked into git (generation-only).
- Public Internet exposure of Swagger UI in production without auth gateway.
- Mobile client code generation from OpenAPI (future FE tooling).