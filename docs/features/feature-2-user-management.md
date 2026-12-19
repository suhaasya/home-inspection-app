# Feature 2: Admin Inspector Onboarding, Profile Editing & Activate/Deactivate Management

## 1. Goal
Enable Admins to onboard new `INSPECTOR` and `ADMIN` team members, edit user profiles, reset forgotten passwords with one-time temporary passwords, and activate/deactivate accounts safely without deleting historical inspection data. Allow all authenticated users to edit their own basic profile details (`name`, `phone`, `license_number`).

---

## 2. Business Rules & Guardrails
- **Role Creation:** Admins can create both `INSPECTOR` and `ADMIN` accounts (`usr_...`).
- **Self-Protection Guardrails:**
  - Admin cannot deactivate themselves (`400 invalid_request_error`, `code: "self_action_forbidden"`).
  - Admin cannot demote themselves from `ADMIN` to `INSPECTOR` (`400 invalid_request_error`, `code: "self_action_forbidden"`).
  - Cannot deactivate the last remaining active `ADMIN` (`409 conflict_error`, `code: "last_admin_protected"`).
- **Deactivation Behavior:** Setting `is_active = false` immediately revokes all `refresh_tokens` for that user in the same transaction.
- **Email Uniqueness:** Emails stored lowercase & trimmed; duplicates return `409 conflict_error` (`code: "email_already_exists"`, `param: "email"`).
- **Temporary Passwords:** Manual (min 8 chars) or auto-generated 12-char strong password; sets `must_change_password = true`, revokes refresh tokens on reset, and returns `temporary_password` **once**.
- **Self-Edit Scope:** Inspectors/Admins update own `name`, `phone`, and `license_number` via `PATCH /v1/users/me`.

---

## 3. REST API Contract (Stripe Parity)

### `GET /v1/users` *(Admin Only)*
- **Query Params:** `search` (name, email, or license #), `role` (`ADMIN` | `INSPECTOR`), `is_active` (`true` | `false`), `limit` (default `20`, max `100`), `starting_after`, `ending_before`.
- **Response (`200 OK`):** Stripe `list` envelope:
  ```json
  {
    "object": "list",
    "url": "/v1/users",
    "has_more": false,
    "data": [
      {
        "id": "usr_01JFW9X2K8M3N4P5Q6R7S8T9V0",
        "object": "user",
        "name": "Jane Doe",
        "email": "jane@acme.com",
        "phone": "+1-555-0100",
        "license_number": "HI-12345",
        "role": "INSPECTOR",
        "is_active": true,
        "must_change_password": false,
        "created": 1764942000,
        "updated": 1764942000
      }
    ]
  }
  ```

### `POST /v1/users` *(Admin Only, supports `Idempotency-Key`)*
- **Request:**
  ```json
  {
    "name": "Jane Doe",
    "email": "jane@acme.com",
    "phone": "+1-555-0100",
    "license_number": "HI-12345",
    "role": "INSPECTOR",
    "temporary_password": "optional-min-8-chars"
  }
  ```
- **Response (`201 Created`):**
  ```json
  {
    "id": "usr_01J...",
    "object": "user",
    "name": "Jane Doe",
    "email": "jane@acme.com",
    "phone": "+1-555-0100",
    "license_number": "HI-12345",
    "role": "INSPECTOR",
    "is_active": true,
    "must_change_password": true,
    "temporary_password": "generated-or-provided-password",
    "created": 1764942000,
    "updated": 1764942000
  }
  ```

### `GET /v1/users/{id}` *(Admin Only)*
- **Response (`200 OK`):** `user` object (includes `inspection_count`).

### `PATCH /v1/users/{id}` *(Admin Only)*
- **Request:** Partial update of `{ "name", "email", "phone", "license_number", "role" }`.
- **Response (`200 OK`):** Updated `user` object.

### `POST /v1/users/{id}/deactivate` & `POST /v1/users/{id}/activate` *(Admin Only, Stripe action pattern)*
- **Behavior:** Toggles `is_active`; `/deactivate` revokes all active `refresh_tokens` transactionally.
- **Response (`200 OK`):** Updated `user` object.

### `POST /v1/users/{id}/reset_password` *(Admin Only, supports `Idempotency-Key`)*
- **Request:** `{ "temporary_password": "optional-min-8-chars" }`
- **Response (`200 OK`):** `{ "id": "usr_...", "object": "password_reset", "temporary_password": "...", "must_change_password": true }`.

### `PATCH /v1/users/me` *(Authenticated: Admin & Inspector)*
- **Request:** `{ "name": "Jane Doe", "phone": "+1-555-0199", "license_number": "HI-12345" }`
- **Response (`200 OK`):** Updated `user` object.

---

## 4. Mobile UI Screens (NitroUI)
1. **Team Management (`Admin -> Team`):** Search bar, status filter (`All` | `Active` | `Inactive`), cursor-paginated list, `+ Add Member` button.
2. **Add Team Member:** Inputs + auto-generate temp password option → **One-Time Credentials Sheet** with Copy button.
3. **Edit Team Member:** Edit fields, **Reset Password** action, **Deactivate / Activate** toggle (disabled for Admin's own row).
4. **Profile (`Profile` tab):** Editable `name`, `phone`, `license_number`; read-only `email`, `role`; Change Password & Logout.

---

## 5. Acceptance Criteria
- [ ] Admin can onboard Inspectors & Admins with manual or auto-generated temp passwords and idempotency support.
- [ ] Admin can edit profiles, reset passwords, and activate/deactivate users while self-deactivation/self-demotion/last-admin guardrails hold.
- [ ] Inspectors receive `403 permission_error` on `/v1/users` admin routes and can only edit own `name`, `phone`, `license_number` via `PATCH /v1/users/me`.
