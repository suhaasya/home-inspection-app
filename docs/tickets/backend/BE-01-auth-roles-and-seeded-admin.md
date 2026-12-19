# BE-01: JWT Authentication, Roles, Seeded Admin & Immediate Deactivation

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-1-auth-and-navigation.md](../../features/feature-1-auth-and-navigation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-00`
- **Status:** `DONE`

## Goal
Implement JWT access + DB-backed rotating refresh token authentication for `ADMIN` and `INSPECTOR` roles with prefixed ULIDs (`usr_`, `rtk_`), idempotent Admin seeding, per-request `is_active` enforcement, and mandatory first-login password change enforcement.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V1__create_auth_tables.sql`):**
  - Create `users` (`id VARCHAR(40) PK` `usr_...`, `name`, `email` unique lowercase, `password_hash`, `phone`, `license_number`, `role`, `is_active`, `must_change_password`, `created_at`, `updated_at`).
  - Create `refresh_tokens` (`id VARCHAR(40) PK` `rtk_...`, `user_id VARCHAR(40) FK`, `token_hash` SHA-256 unique, `expires_at`, `revoked_at`, `created_at`).
- [ ] **Admin Seeder (`ApplicationRunner`):**
  - Idempotently seed initial `ADMIN` (`usr_...`, `must_change_password = false`, BCrypt strength 12) from `APP_SEED_ADMIN_EMAIL`, `APP_SEED_ADMIN_PASSWORD`, `APP_SEED_ADMIN_NAME` if zero `ADMIN` rows exist.
- [ ] **Security Filter & Token Service (`auth/`):**
  - HMAC-SHA256 JWT access token (15-min TTL, claims `sub`, `email`, `role`, `iat`, `exp`) + 32-byte random opaque refresh token (30-day TTL, rotated on refresh, bulk-revocable).
  - `JwtAuthenticationFilter` loads live `is_active`, `role`, and `must_change_password` on every request:
    - `is_active == false` → `401 authentication_error` (`code: "account_deactivated"`).
    - `must_change_password == true` outside `{GET /v1/auth/me, POST /v1/auth/change_password, POST /v1/auth/logout}` → `403 permission_error` (`code: "password_change_required"`).
  - Permit public access only to `/v1/health`, `/actuator/health`, `/v1/auth/login`, `/v1/auth/refresh`.
- [ ] **REST Endpoints (Stripe Parity):**
  - `POST /v1/auth/login` → `200` `auth_session` (`object`, `access_token`, `refresh_token`, `expires_in: 900`, `user` with `object: "user"` & Unix epoch `created`/`updated`).
  - `POST /v1/auth/refresh` → `200` rotated `auth_session`.
  - `POST /v1/auth/logout` → `200` `{ "object": "auth_session", "revoked": true }`.
  - `GET /v1/auth/me` → `200` `user` object.
  - `POST /v1/auth/change_password` → validates `current_password`/`new_password` (min 8 chars, differs from current), clears `must_change_password`, revokes old refresh tokens, returns fresh `auth_session`.

## Acceptance Criteria
- [ ] Initial Admin (`usr_...`) is seeded idempotently on startup.
- [ ] All auth endpoints follow Stripe `snake_case`, `object` discriminator, Unix timestamps, and `{ error }` envelope.
- [ ] Deactivating a user causes their next active-JWT call to return `401 (account_deactivated)`.
- [ ] Users with `must_change_password = true` receive `403 (password_change_required)` on business routes until changed.
