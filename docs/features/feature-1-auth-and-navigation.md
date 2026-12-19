# Feature 1: Authentication, Roles, Seeded Admin & Role-Based Navigation

## 1. Goal
Implement secure JWT-based authentication for `ADMIN` and `INSPECTOR` users, automatic seeding of the initial Admin account, immediate API lockout for deactivated users, mandatory first-login password change for onboarded inspectors, and role-based bottom-tab navigation in the NitroUI mobile app — following [API-DESIGN.md](../API-DESIGN.md).

---

## 2. Database Schema (Flyway `V1__create_auth_tables.sql`)

### `users`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`usr_...`) |
| `name` | `VARCHAR(120)` | `NOT NULL` | Full display name |
| `email` | `VARCHAR(255)` | `NOT NULL UNIQUE` | Stored lowercase & trimmed |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | BCrypt (strength 12) |
| `phone` | `VARCHAR(40)` | `NULL` | Optional contact phone |
| `license_number` | `VARCHAR(80)` | `NULL` | Inspector license # (shown on PDFs) |
| `role` | `VARCHAR(20)` | `NOT NULL` | `ADMIN` or `INSPECTOR` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT true` | `false` immediately blocks API access |
| `must_change_password` | `BOOLEAN` | `NOT NULL DEFAULT false` | `true` for newly onboarded inspectors |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Serialized as Unix epoch `created` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Serialized as Unix epoch `updated` |

### `refresh_tokens`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`rtk_...`) |
| `user_id` | `VARCHAR(40)` | `NOT NULL REFERENCES users(id)` | Indexed |
| `token_hash` | `VARCHAR(64)` | `NOT NULL UNIQUE` | SHA-256 hex digest of opaque token |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | 30 days from creation |
| `revoked_at` | `TIMESTAMPTZ` | `NULL` | Set on logout, rotation, password change, or deactivation |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | |

---

## 3. Initial Admin Seeding
- On Spring Boot startup (`ApplicationRunner`), if `users` has **zero** `ADMIN` rows, seed an initial `ADMIN` (`usr_...`) using:
  - `APP_SEED_ADMIN_EMAIL` (default local: `admin@homeinspection.local`)
  - `APP_SEED_ADMIN_PASSWORD` (default local: `Admin123!`)
  - `APP_SEED_ADMIN_NAME` (default: `System Admin`)
- `must_change_password` is `false` for the seeded Admin. Idempotent on restart.

---

## 4. Security & Token Lifecycle
- **Access Token (JWT):** HMAC-SHA256 (`APP_JWT_SECRET`, min 256-bit), **15-minute TTL**, claims: `sub` (`usr_...`), `email`, `role`, `iat`, `exp`.
- **Refresh Token (Opaque):** 32-byte random URL-safe string (SHA-256 hash stored in `refresh_tokens`), **30-day TTL**, rotated on every `/v1/auth/refresh`, bulk-revoked on password change or deactivation.
- **Immediate Deactivation Enforcement:** Auth filter loads live `is_active`, `role`, and `must_change_password` from PostgreSQL on every request. If `is_active == false` → `401` (`error.type: "authentication_error"`, `error.code: "account_deactivated"`).
- **Mandatory Password Change Guard:** When `must_change_password == true`, all endpoints except `GET /v1/auth/me`, `POST /v1/auth/change_password`, and `POST /v1/auth/logout` return `403` (`error.type: "permission_error"`, `error.code: "password_change_required"`).

---

## 5. REST API Contract (Stripe Parity)

### `POST /v1/auth/login` *(Public)*
- **Request:** `{ "email": "jane@acme.com", "password": "..." }`
- **Response (`200 OK`):**
  ```json
  {
    "object": "auth_session",
    "access_token": "eyJ...",
    "refresh_token": "opaque...",
    "expires_in": 900,
    "user": {
      "id": "usr_01JFW9X2K8M3N4P5Q6R7S8T9V0",
      "object": "user",
      "name": "Jane Doe",
      "email": "jane@acme.com",
      "phone": "+1-555-0100",
      "license_number": "HI-12345",
      "role": "INSPECTOR",
      "is_active": true,
      "must_change_password": true,
      "created": 1764942000,
      "updated": 1764942000
    }
  }
  ```

### `POST /v1/auth/refresh` *(Public)*
- **Request:** `{ "refresh_token": "opaque..." }`
- **Response (`200 OK`):** Same `auth_session` shape with rotated `refresh_token`.

### `POST /v1/auth/logout` *(Authenticated)*
- **Request:** `{ "refresh_token": "opaque..." }`
- **Response (`200 OK`):** `{ "object": "auth_session", "revoked": true }`.

### `GET /v1/auth/me` *(Authenticated)*
- **Response (`200 OK`):** Current `user` object.

### `POST /v1/auth/change_password` *(Authenticated)*
- **Request:** `{ "current_password": "...", "new_password": "..." }`
- **Validation:** `new_password` min 8 chars, must differ from `current_password`.
- **Response (`200 OK`):** Fresh `auth_session` with rotated tokens and `must_change_password: false`.

---

## 6. Mobile App Behavior & Navigation (NitroUI)
- Store `access_token` and `refresh_token` in native secure storage (iOS Keychain / Android EncryptedSharedPreferences via Nitro Module).
- Deduplicated `401` refresh interceptor; if refresh fails (`account_deactivated` or expired), clear tokens and route to Login with banner.
- **Unauthenticated Stack:** `LoginScreen`.
- **Forced Password Change Gate:** `ForceChangePasswordScreen` when `user.must_change_password === true`.
- **Authenticated Root Tabs:**
  - `INSPECTOR`: `Inspections` | `Profile`
  - `ADMIN`: `Inspections` | `Admin` (hub → Team, Company Settings, Comment Library) | `Profile`

---

## 7. Acceptance Criteria
- [ ] First backend startup seeds the default `ADMIN` account (`usr_...`) idempotently.
- [ ] Login, refresh rotation, logout, `/v1/auth/me`, and `/v1/auth/change_password` adhere to Stripe JSON/error conventions.
- [ ] Deactivating an inspector immediately returns `401 (account_deactivated)` on their next call and kicks mobile to Login.
- [ ] Users with `must_change_password = true` are blocked (`403 password_change_required`) until password is changed.
- [ ] Mobile renders role-scoped tabs (`Inspections | Profile` vs `Inspections | Admin | Profile`).
