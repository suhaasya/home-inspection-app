# BE-08: Asynchronous Server-Side Typst PDF Generation & Job Queue

- **Track:** Backend (Java 21 + Spring Boot 3 + Typst Rust CLI)
- **Feature Spec:** [feature-8-pdf-generation.md](../../features/feature-8-pdf-generation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-03`, `BE-07`
- **Status:** `TODO`

## Goal
Build an asynchronous, bounded-pool PDF generation pipeline (`pdf_...`) invoking the **Typst** Rust binary (`typst compile`) against a data-driven `.typ` template and S3/MinIO photos, storing the resulting PDF privately, tracking staleness, and exposing Stripe-parity job submission & polling endpoints.

## Scope & Implementation Tasks
- [ ] **Configuration & Flyway Migration (`V7__create_pdf_jobs_table.sql`):**
  - Add Typst config properties (`app.typst.binary=typst`, `app.typst.timeout-seconds=30`) and startup check logging the detected `typst --version`.
  - Create `pdf_jobs` (`id VARCHAR(40) PK` `pdf_...`, `inspection_id VARCHAR(40) FK`, `requested_by VARCHAR(40) FK`, `status`, `mark_completed`, `storage_key`, `file_size_bytes`, `error_message`, `created_at`, `started_at`, `completed_at`).
- [ ] **Async Worker & Deduplication (`pdf/`):**
  - Dedicated `@Async("pdfTaskExecutor")` (`corePoolSize = 2`, `maxPoolSize = 4`, `queueCapacity = 50`).
  - Deduplication: active `PENDING`/`PROCESSING` job for `{inspection_id}` is returned (`202 Accepted`) instead of queuing duplicate work.
  - On `SUCCEEDED`: upload PDF to `inspections/{inspection_id}/reports/{job_id}.pdf`, update `pdf_storage_key` & `pdf_generated_at` **without** bumping `inspections.updated_at`, set `status = COMPLETED` if `mark_completed == true`, and delete previous PDF object from S3/MinIO.
- [ ] **Typst Template & Sandboxed Process Runner (`resources/templates/typst/inspection-report.typ`):**
  - Create isolated per-job temp directory (`/tmp/pdf-job-{job_id}/`), write structured `data.json`, download logo/cover/defect/item images directly from S3/MinIO into `assets/`, and copy `inspection-report.typ`.
  - Execute `typst compile --root <jobDir> --font-path <fontsDir> inspection-report.typ output.pdf` via `ProcessBuilder` with 30s timeout, capturing `stderr` on non-zero exit, and cleaning up the temp directory in `finally`.
  - Author `inspection-report.typ` reading `#json("data.json")` to render: Cover Page, Scope & Disclaimer, Executive Summary (`SAFETY_HAZARD` + `MAJOR`), and 10 Section-by-Section Details with running headers, `Page X of Y`, and unbreakable defect/photo cards.
- [ ] **REST Endpoints (Authenticated, Scoped, Stripe Parity):**
  - `POST /v1/inspections/{inspection_id}/pdf_jobs` *(supports `Idempotency-Key`, body `{ "mark_completed": true }`)* → `202 Accepted` `pdf_job` (`pdf_...`).
  - `GET /v1/inspections/{inspection_id}/pdf_jobs/{job_id}` → `200` `pdf_job` (with `pdf_url`, `file_name`, `file_size_bytes`, Unix epoch `created`/`started_at`/`completed_at`).
  - `GET /v1/inspections/{inspection_id}/pdf` *(supports `?expand[]=active_job`)* → `200` `inspection_pdf` (`has_pdf`, `is_outdated`, `active_job`, `pdf_url`, `file_name`, `generated_at`).

## Acceptance Criteria
- [ ] `POST /v1/inspections/{id}/pdf_jobs` returns `202 Accepted` (`pdf_...`) with deduplication and `Idempotency-Key` support.
- [ ] Generated PDF renders cleanly with `%PDF-` header, all 4 sections, running headers/page numbers, and embedded annotated photos.
- [ ] Any edit after generation flips `is_outdated = true` until regenerated; `mark_completed: true` transitions to `COMPLETED` without marking outdated.
