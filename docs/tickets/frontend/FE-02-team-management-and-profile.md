# FE-02: Admin Team Management Screens & User Profile Editing

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-2-user-management.md](../../features/feature-2-user-management.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-01`, `BE-02`
- **Status:** `TODO`

## Goal
Build the Admin Team / Inspector Management UI (`GET/POST/PATCH /v1/users`, `/activate`, `/deactivate`, `/reset_password`) with cursor pagination and one-time credentials sheet, plus the shared Profile & Change Password screen (`PATCH /v1/users/me`).

## Scope & Implementation Tasks
- [ ] **Admin Team List (`Admin -> Team`):**
  - Search bar + status filter (`All` | `Active` | `Inactive`) + cursor-paginated infinite scroll (`limit`, `starting_after`, `has_more`) against `GET /v1/users`.
  - List rows showing `name`, `role` badge, `license_number`, `is_active` pill, and `+ Add Member` button.
- [ ] **Add Team Member (`POST /v1/users` with `Idempotency-Key`):**
  - Inputs: `name`, `email`, `phone`, `license_number`, `role`, optional `temporary_password` (with "Auto-generate" option).
  - On `201`: display **One-Time Credentials Sheet** with email + `temporary_password` and one-tap Copy button.
- [ ] **Edit Team Member:**
  - Load `GET /v1/users/{id}`, edit fields via `PATCH /v1/users/{id}`.
  - **Reset Password** → `POST /v1/users/{id}/reset_password` (with `Idempotency-Key`) → one-time password modal with Copy button.
  - **Deactivate / Activate** → `POST /v1/users/{id}/deactivate` or `/activate` with confirmation (disabled on Admin's own row).
- [ ] **Shared Profile Screen (`Profile` tab):**
  - Editable `name`, `phone`, `license_number` via `PATCH /v1/users/me`; read-only `email` & `role`; Change Password & Logout.

## Acceptance Criteria
- [ ] Admin can cursor-browse/search team members, onboard new users (idempotently), copy one-time temp credentials, edit details, reset passwords, and activate/deactivate accounts.
- [ ] Stripe `error.param` validation/conflict errors (e.g., `email_already_exists`) render inline on the matching field.
- [ ] Both roles can update their own `name`, `phone`, and `license_number` and change password from `Profile`.
