# FE-08: Report Preview, Async PDF Polling, Native Viewer & OS Share Sheet

- **Track:** Frontend / Mobile (NitroUI + TypeScript + Nitro Modules)
- **Feature Spec:** [feature-8-pdf-generation.md](../../features/feature-8-pdf-generation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-07`, `BE-08`
- **Status:** `TODO`

## Goal
Build the Report Preview & PDF Share screen wired to Stripe-parity PDF job endpoints (`/v1/inspections/{id}/pdf`, `/v1/inspections/{id}/pdf_jobs`), with unchecked-item warnings, "Mark Completed" toggle, async polling, staleness banner, native PDF preview, and native OS Share Sheet.

## Scope & Implementation Tasks
- [ ] **Native PDF Preview & Share Nitro Module (`FileShare.nitro.ts` — Swift & Kotlin):**
  - Download presigned `pdf_url` to local cache as `file_name` (`Inspection-{AddressSlug}-{YYYY-MM-DD}.pdf`).
  - `previewPdf(localFilePath)` via iOS `QLPreviewController` / Android `FileProvider` PDF intent.
  - `sharePdf(localFilePath)` via iOS `UIActivityViewController` / Android `ACTION_SEND` Share Sheet.
- [ ] **Report Preview & PDF Share Screen (`src/features/pdf/ReportPreviewScreen.tsx`):**
  - Load `GET /v1/inspections/{id}/pdf?expand[]=active_job`, inspection progress/defects, and `GET /v1/company_settings`.
  - **Pre-Flight Summary:** Completion count, amber non-blocking warning if unchecked items > 0, severity totals, and **"Mark inspection as Completed"** toggle (ON by default).
  - **Generation & Staleness:**
    - When `has_pdf && is_outdated`: show `"Report edited since last PDF"` banner + **Regenerate PDF** button.
    - Tapping Generate/Regenerate calls `POST /v1/inspections/{id}/pdf_jobs` (`{ "mark_completed": boolean }` + `Idempotency-Key`) → polls `GET .../pdf_jobs/{job_id}` every **1.5s** until `SUCCEEDED`, `FAILED`, unmount, or 90s timeout.
    - Resumes polling automatically if `active_job` is already `PENDING`/`PROCESSING` on mount.
  - **Preview & Share Actions (when `has_pdf === true`):** **View PDF** & **Share PDF** buttons (caching by `generated_at` Unix timestamp).

## Acceptance Criteria
- [ ] Non-blocking unchecked warning and "Mark inspection as Completed" toggle work as specified.
- [ ] Async polling resumes across screen re-entry (`active_job`) and handles `FAILED` with Retry.
- [ ] `is_outdated` triggers the Regenerate banner after any edit; downloaded PDF opens cleanly in native Preview and OS Share Sheet on iOS & Android.
