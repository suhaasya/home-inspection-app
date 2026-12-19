# FE-01: Secure Token Storage, Auth Flows & Role-Based Bottom-Tab Navigation

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-1-auth-and-navigation.md](../../features/feature-1-auth-and-navigation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-00`, `BE-01`
- **Status:** `TODO`

## Goal
Implement secure native token storage, Login, Force Change Password gate, automatic deduplicated `401` refresh / deactivation kickout, and role-based bottom-tab navigation (`Inspections | Profile` for Inspectors; `Inspections | Admin | Profile` for Admins).

## Scope & Implementation Tasks
- [ ] **Secure Native Token Storage (Nitro Module):**
  - Implement/wire `SecureStorage.nitro.ts` backed by iOS Keychain and Android EncryptedSharedPreferences storing `access_token` and `refresh_token`.
- [ ] **Auth Context & 401 Refresh Interceptor (`src/features/auth/`):**
  - On launch: if tokens exist, call `GET /v1/auth/me` (refreshing transparently via `POST /v1/auth/refresh` if expired).
  - Deduplicate concurrent `401` refreshes; if refresh fails (`error.code === "account_deactivated"` or expired), clear secure storage and route to Login with banner.
  - Handle `403` (`error.code === "password_change_required"`) by routing immediately to `ForceChangePasswordScreen`.
- [ ] **Auth Screens:**
  - `LoginScreen` (`POST /v1/auth/login`): email, password, show/hide toggle, inline Stripe error display.
  - `ForceChangePasswordScreen` (`POST /v1/auth/change_password`): Current Password, New Password (min 8 chars), Confirm Password, Save (stores fresh `auth_session`), and Logout button.
- [ ] **Role-Based Navigation Shell (`src/navigation/`):**
  - `INSPECTOR`: `Inspections` | `Profile`
  - `ADMIN`: `Inspections` | `Admin` (hub → Team, Company Settings, Comment Library) | `Profile`

## Acceptance Criteria
- [ ] `ADMIN` login shows 3 tabs; `INSPECTOR` login shows 2 tabs.
- [ ] Users with `must_change_password: true` are locked onto `ForceChangePasswordScreen` until updated.
- [ ] Expired access tokens refresh silently; deactivated users (`account_deactivated`) are kicked back to Login with a clear message.
- [ ] Logout calls `POST /v1/auth/logout` and clears native secure storage.
