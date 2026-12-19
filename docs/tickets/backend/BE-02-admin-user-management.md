# BE-02: Admin User Onboarding, Profile Editing, Password Reset & Deactivation

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-2-user-management.md](../../features/feature-2-user-management.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-01`
- **Status:** `DONE`

## Goal
Expose Admin-only `/v1/users` endpoints (cursor-paginated, idempotent) to onboard `INSPECTOR` and `ADMIN` accounts with one-time temporary passwords, edit profiles, reset passwords, and activate/deactivate users safely, plus `PATCH /v1/users/me` for self-service profile editing.

## Scope & Implementation Tasks
- [ ] **User Management Service (`users/`):**
  - Normalize emails (`trim().toLowerCase()`); duplicates return `409 conflict_error` (`code: "email_already_exists"`, `param: "email"`).
  - Generate 12-char strong `temporary_password` whenever omitted on creation or reset; set `must_change_password = true`.
  - Enforce guardrails: self-deactivation/self-demotion → `400 invalid_request_error` (`code: "self_action_forbidden"`); deactivating last active `ADMIN` → `409 conflict_error` (`code: "last_admin_protected"`).
  - Revoke all active `refresh_tokens` transactionally on deactivation or password reset.
- [ ] **REST Endpoints (Admin Only — `@PreAuthorize("hasRole('ADMIN')")`):**
  - `GET /v1/users` — Stripe cursor-paginated `list` (`limit`, `starting_after`, `ending_before`) with filters `search`, `role`, `is_active`.
  - `POST /v1/users` *(supports `Idempotency-Key`)* — creates `usr_...`, returns `201` `user` object including one-time `temporary_password`.
  - `GET /v1/users/{id}` — returns `user` object (including `inspection_count`).
  - `PATCH /v1/users/{id}` — partial update (`name`, `email`, `phone`, `license_number`, `role`).
  - `POST /v1/users/{id}/deactivate` & `POST /v1/users/{id}/activate` — Stripe action endpoints returning updated `user`.
  - `POST /v1/users/{id}/reset_password` *(supports `Idempotency-Key`)* — returns `200` `{ "id": "usr_...", "object": "password_reset", "temporary_password": "...", "must_change_password": true }`.
- [ ] **Self-Profile Endpoint (Authenticated):**
  - `PATCH /v1/users/me` — updates only `name`, `phone`, `license_number`, returning updated `user`.

## Acceptance Criteria
- [ ] Admin can onboard Inspectors & Admins (manual or auto-generated temp password, idempotent), edit, reset password, and activate/deactivate.
- [ ] Cursor pagination (`limit`, `starting_after`, `has_more`) and self/last-admin guardrails work cleanly.
- [ ] Inspectors receive `403 permission_error` on Admin `/v1/users` routes and can only edit own `name`, `phone`, `license_number` via `PATCH /v1/users/me`.
