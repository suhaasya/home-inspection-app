# Feature 8: Server-Side Typst PDF Generation & Native OS Share Sheet Delivery

## 1. Goal
Generate a clean, branded, photo-backed **PDF inspection report** asynchronously on the Spring Boot backend using the **Typst** Rust typesetting binary (`.typ` template + `data.json`), store it privately in S3/MinIO, track staleness when a report is edited, and allow inspectors/admins to preview and share the PDF via the native iOS/Android Share Sheet — with strict Stripe API parity.

---

## 2. Database Schema (Flyway `V7__create_pdf_jobs_table.sql`)

### `pdf_jobs`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`pdf_...`) |
| `inspection_id` | `VARCHAR(40)` | `NOT NULL REFERENCES inspections(id) ON DELETE CASCADE` | Indexed |
| `requested_by` | `VARCHAR(40)` | `NOT NULL REFERENCES users(id)` | |
| `status` | `VARCHAR(20)` | `NOT NULL DEFAULT 'PENDING'` | `PENDING`, `PROCESSING`, `SUCCEEDED`, `FAILED` |
| `mark_completed` | `BOOLEAN` | `NOT NULL DEFAULT true` | |
| `storage_key` | `VARCHAR(512)` | `NULL` | `inspections/{inspection_id}/reports/{job_id}.pdf` |
| `file_size_bytes` | `BIGINT` | `NULL` | |
| `error_message` | `VARCHAR(500)` | `NULL` | Safe user-facing error if `FAILED` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `created` |
| `started_at` | `TIMESTAMPTZ` | `NULL` | Unix epoch `started_at` |
| `completed_at` | `TIMESTAMPTZ` | `NULL` | Unix epoch `completed_at` |

> On `SUCCEEDED`, the worker updates `inspections.pdf_storage_key`, `inspections.pdf_generated_at = now()`, and (if `mark_completed == true`) `inspections.status = 'COMPLETED'` **without** bumping `inspections.updated_at`, then deletes the previous PDF object from S3/MinIO.

---

## 3. Async Execution & Rendering Pipeline
- **Bounded Async Worker:** `@Async("pdfTaskExecutor")` (`corePoolSize = 2`, `maxPoolSize = 4`, `queueCapacity = 50`).
- **Deduplication:** Active `PENDING`/`PROCESSING` job for `{inspection_id}` is returned (`202 Accepted`) instead of queuing duplicate work.
- **Staleness Detection:** `is_outdated = (pdf_generated_at != null && updated > pdf_generated_at)`.
- **Typst PDF Compilation (Rust Binary):**
  - Creates an isolated per-job temp directory (`/tmp/pdf-job-{job_id}/`), writes `data.json`, downloads logo/cover/defect/item images directly from S3/MinIO into `assets/`, and invokes `typst compile --root <jobDir> inspection-report.typ output.pdf` via `ProcessBuilder` (30s timeout, configurable `APP_TYPST_BINARY`, bundled fonts for deterministic rendering across macOS/Linux, guaranteed temp dir cleanup in `finally`).
  - Renders Cover Page, Scope & Disclaimer, Executive Summary (`SAFETY_HAZARD` + `MAJOR`), and 10 Section-by-Section Details with running headers & `Page X of Y`.

---

## 4. REST API Contract (Stripe Parity)

### `POST /v1/inspections/{inspection_id}/pdf_jobs` *(Authenticated, Scoped, supports `Idempotency-Key`)*
- **Request:** `{ "mark_completed": true }` (optional; defaults to `true`).
- **Response (`202 Accepted`):**
  ```json
  {
    "id": "pdf_01J...",
    "object": "pdf_job",
    "inspection": "ins_01J...",
    "status": "PENDING",
    "mark_completed": true,
    "pdf_url": null,
    "file_name": null,
    "file_size_bytes": null,
    "error_message": null,
    "created": 1764943000,
    "started_at": null,
    "completed_at": null
  }
  ```

### `GET /v1/inspections/{inspection_id}/pdf_jobs/{job_id}` *(Authenticated, Scoped)*
- **Response (`200 OK`):** `pdf_job` object; when `status == "SUCCEEDED"`, populates `pdf_url` (15-min presigned GET), `file_name` (`Inspection-{AddressSlug}-{YYYY-MM-DD}.pdf`), `file_size_bytes`, and `completed_at` (Unix epoch).

### `GET /v1/inspections/{inspection_id}/pdf` *(Authenticated, Scoped)*
- Supports `?expand[]=active_job`.
- **Response (`200 OK`):**
  ```json
  {
    "object": "inspection_pdf",
    "inspection": "ins_01J...",
    "has_pdf": true,
    "is_outdated": false,
    "active_job": null,
    "pdf_url": "https://presigned-get-url...",
    "file_name": "Inspection-742-Evergreen-Terrace-2026-12-05.pdf",
    "generated_at": 1764943006
  }
  ```

---

## 5. Mobile UI Screen (`Report Preview & PDF Share`)
- **Pre-Flight Summary:** Shows completion progress, amber warning if unchecked items > 0 (non-blocking), severity counts, and **"Mark inspection as Completed"** toggle (ON by default).
- **Staleness & Polling:** Shows `"Outdated — Regenerate"` banner when `is_outdated === true`; polls `GET .../pdf_jobs/{job_id}` every 1.5s while active; resumes polling if `active_job` exists on mount.
- **Preview & Share:** Downloads to local cache as `Inspection-{AddressSlug}-{Date}.pdf` for native iOS QuickLook / Android PDF Viewer and native OS Share Sheet.

---

## 6. Acceptance Criteria
- [ ] `POST /v1/inspections/{id}/pdf_jobs` returns `202 Accepted` (`pdf_...`) with deduplication and `Idempotency-Key` support.
- [ ] Generated PDF renders all 4 sections, running headers/page numbers, and embedded annotated photos.
- [ ] Any edit after generation flips `is_outdated = true` until regenerated.
- [ ] Mobile downloads and shares the PDF via native OS Share Sheet on iOS & Android.
