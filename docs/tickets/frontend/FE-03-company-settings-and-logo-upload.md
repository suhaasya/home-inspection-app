# FE-03: Admin Company Settings Screen & Logo Upload

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-3-company-settings.md](../../features/feature-3-company-settings.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-01`, `BE-03`
- **Status:** `TODO`

## Goal
Build the Admin-only Company Settings screen (`/v1/company_settings`) for managing company branding, logo upload/replacement/removal, and editing the default legal disclaimer embedded in generated PDFs.

## Scope & Implementation Tasks
- [ ] **Company Settings API Hook (`src/features/admin/company/`):**
  - Wire `GET /v1/company_settings`, `PUT /v1/company_settings`, `POST /v1/company_settings/logo` (`multipart/form-data`, `Idempotency-Key`), and `DELETE /v1/company_settings/logo`.
- [ ] **Company Settings Screen (`Admin -> Company Settings`):**
  - **Logo Card:** Preview `logo_url` (or monogram placeholder), **Upload / Replace Logo** (gallery picker validating PNG/JPEG/WebP ≤ 5 MB) with upload progress, and **Remove Logo** with confirmation.
  - **Form Fields:** `company_name` (required), `phone`, `email`, `website`, and multiline `default_disclaimer` with character counter (`0 / 15,000`).
  - Save via `PUT /v1/company_settings`, mapping Stripe `error.param` inline to fields, with success toast.

## Acceptance Criteria
- [ ] Screen loads seeded company settings and displays the current logo via presigned `logo_url`.
- [ ] Admin can upload, replace, and remove the logo and update company details & disclaimer with inline Stripe error mapping.
- [ ] Screen is accessible only from the Admin hub.
