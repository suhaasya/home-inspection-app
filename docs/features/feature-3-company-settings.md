# Feature 3: Admin Company Settings & Logo Upload

## 1. Goal
Allow Admins to configure company branding (company name, logo, phone, email, website) and the default legal scope/disclaimer text automatically embedded into every generated PDF report.

---

## 2. Database Schema (Flyway `V2__create_company_settings.sql`)

### `company_settings` (Singleton Row)
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Fixed singleton prefixed ULID (`cmp_...`) |
| `company_name` | `VARCHAR(160)` | `NOT NULL` | Default: `"Home Inspection Services"` |
| `logo_storage_key` | `VARCHAR(512)` | `NULL` | S3/MinIO key (`company/logo/{id}.{ext}`) |
| `phone` | `VARCHAR(40)` | `NULL` | |
| `email` | `VARCHAR(255)` | `NULL` | |
| `website` | `VARCHAR(255)` | `NULL` | |
| `default_disclaimer` | `TEXT` | `NOT NULL` | Pre-seeded standard non-invasive visual inspection scope & disclaimer |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Serialized as Unix epoch `updated` |
| `updated_by` | `VARCHAR(40)` | `NULL REFERENCES users(id)` | Expandable via `?expand[]=updated_by` |

> **Application Rule:** PDF generation (Feature 8) always reads the live `company_settings` row. Already-generated PDFs stored in S3/MinIO remain frozen unless regenerated.

---

## 3. REST API Contract (Stripe Parity)

### `GET /v1/company_settings` *(Authenticated: Admin & Inspector)*
- Supports `?expand[]=updated_by`.
- **Response (`200 OK`):**
  ```json
  {
    "id": "cmp_01JFW9X2K8M3N4P5Q6R7S8T9V2",
    "object": "company_settings",
    "company_name": "Acme Home Inspections",
    "logo_url": "https://minio-or-s3/presigned-get-url...",
    "phone": "+1-555-0190",
    "email": "info@acmeinspect.com",
    "website": "https://acmeinspect.com",
    "default_disclaimer": "This report is a visual, non-invasive inspection...",
    "updated": 1764942000,
    "updated_by": "usr_01J..."
  }
  ```

### `PUT /v1/company_settings` *(Admin Only)*
- **Request:** `{ "company_name", "phone", "email", "website", "default_disclaimer" }`
- **Validation:** `company_name` 1–160 chars; valid `email` if non-blank; `http://` or `https://` `website` if non-blank; `default_disclaimer` required (max 15,000 chars).
- **Response (`200 OK`):** Updated `company_settings` object with presigned `logo_url`.

### `POST /v1/company_settings/logo` *(Admin Only, `multipart/form-data`, supports `Idempotency-Key`)*
- **Validation:** Allowed MIME types `image/png`, `image/jpeg`, `image/webp`; max **5 MB**.
- **Behavior:** Uploads to private S3/MinIO, updates `logo_storage_key`, deletes previous logo object best-effort after commit.
- **Response (`200 OK`):** Updated `company_settings` object with fresh presigned `logo_url`.

### `DELETE /v1/company_settings/logo` *(Admin Only)*
- **Behavior:** Clears `logo_storage_key` and deletes S3/MinIO object.
- **Response (`200 OK`):** Updated `company_settings` object (`logo_url: null`).

---

## 4. Mobile UI Screen (`Admin -> Company Settings`)
- Logo preview card (or monogram placeholder) with **Upload / Replace Logo** and **Remove Logo** actions + upload progress.
- Editable Company Name, Phone, Email, Website, and multiline Default Legal Disclaimer with character counter.
- Save button mapping Stripe `error.param` inline to form fields.

---

## 5. Acceptance Criteria
- [ ] Flyway seeds singleton `company_settings` (`cmp_...`) with default name and standard residential disclaimer.
- [ ] Admin can update settings and upload/replace/remove logo stored privately in S3/MinIO.
- [ ] Invalid files or >5 MB return `400 invalid_request_error` (`code: "file_too_large"` or `"invalid_file_type"`).
- [ ] Inspectors can `GET /v1/company_settings` (`200`) but receive `403 permission_error` on writes.
