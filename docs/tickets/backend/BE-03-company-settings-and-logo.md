# BE-03: Company Settings & Private S3/MinIO Logo Upload

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-3-company-settings.md](../../features/feature-3-company-settings.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-00`, `BE-01`
- **Status:** `DONE`

## Goal
Implement singleton company branding and default legal disclaimer management at `/v1/company_settings`, including Admin-only logo upload/replacement/deletion stored privately in S3/MinIO and served via short-lived presigned GET URLs.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V2__create_company_settings.sql`):**
  - Create `company_settings` (`id VARCHAR(40) PK` `cmp_...`, `company_name`, `logo_storage_key`, `phone`, `email`, `website`, `default_disclaimer`, `updated_at`, `updated_by VARCHAR(40) FK users`).
  - Seed singleton row with default company name and standard residential visual inspection scope & disclaimer.
- [ ] **Company Settings Service (`company/`):**
  - Enrich response with `object: "company_settings"`, Unix epoch `updated`, freshly signed 15-min presigned `logo_url`, and `?expand[]=updated_by` support.
  - Validate logo uploads (`image/png`, `image/jpeg`, `image/webp`, max **5 MB**); store at `company/logo/{id}.{ext}`; clean up old S3 object after DB commit.
- [ ] **REST Endpoints (Stripe Parity):**
  - `GET /v1/company_settings` *(Authenticated: Admin & Inspector, supports `?expand[]=updated_by`)* → `200` `company_settings`.
  - `PUT /v1/company_settings` *(Admin Only)* → validates `company_name`, `email`, `website`, `default_disclaimer` (returning Stripe `param` errors), returns `200` `company_settings`.
  - `POST /v1/company_settings/logo` *(Admin Only, `multipart/form-data`, supports `Idempotency-Key`)* → returns `200` updated `company_settings`.
  - `DELETE /v1/company_settings/logo` *(Admin Only)* → clears key, deletes S3 object, returns `200` updated `company_settings` (`logo_url: null`).

## Acceptance Criteria
- [ ] Flyway seeds singleton `company_settings` (`cmp_...`).
- [ ] Admin can update settings and upload/replace/remove logo with S3 cleanup and `?expand[]=updated_by`.
- [ ] Invalid files or >5 MB fail with `400 invalid_request_error` (`code: "file_too_large"` / `"invalid_file_type"`).
- [ ] Inspectors can `GET /v1/company_settings` (`200`) and get `403 permission_error` on writes.
