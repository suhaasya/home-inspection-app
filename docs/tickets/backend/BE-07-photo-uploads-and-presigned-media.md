# BE-07: Photo Upload Endpoints, Caps, Validation & Presigned Media URLs

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-7-photos-and-annotation.md](../../features/feature-7-photos-and-annotation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-00`, `BE-06`
- **Status:** `TODO`

## Goal
Implement backend-proxied multipart photo uploads (`pho_...`) for inspection cover photos, defect photos (max 6), and informational checklist item photos (max 4), with server-side validation, `Idempotency-Key` support, S3/MinIO cleanup, and 15-minute presigned GET URLs.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V6__create_photos_table.sql`):**
  - Create `photos` (`id VARCHAR(40) PK` `pho_...`, `inspection_id VARCHAR(40) FK ON DELETE CASCADE`, `defect_id VARCHAR(40) FK ON DELETE CASCADE`, `item_id VARCHAR(40) FK ON DELETE CASCADE`, `storage_key`, `caption`, `sort_order`, `file_size_bytes`, `created_at`).
  - Add `CHECK ((defect_id IS NOT NULL AND item_id IS NULL) OR (defect_id IS NULL AND item_id IS NOT NULL))`.
- [ ] **Media Validation & Storage Service (`media/`):**
  - Validate MIME types (`image/jpeg`, `image/png`, `image/webp`) and max **10 MB** (`400 invalid_request_error`, `code: "file_too_large"` / `"invalid_file_type"`).
  - Enforce caps: 1 Cover Photo (replaces & cleans up old S3 object), max **6** per defect, max **4** per item (`400 invalid_request_error`, `code: "photo_limit_exceeded"`).
  - Validate `defect_id`/`item_id` belongs to `{inspection_id}`; bump `inspections.updated_at` on upload/edit/delete.
  - Enrich photo DTOs (`object: "photo"`, Unix epoch `created`) with 15-min presigned `image_url`; hook S3 cleanup into defect & custom item deletion.
- [ ] **REST Endpoints (Authenticated, Scoped, Stripe Parity):**
  - `POST /v1/inspections/{inspection_id}/cover_photo` (`multipart/form-data`: `file`, supports `Idempotency-Key`) → `200` updated `inspection`.
  - `DELETE /v1/inspections/{inspection_id}/cover_photo` → `200` `{ "id": "ins_...", "object": "cover_photo", "deleted": true }`.
  - `POST /v1/inspections/{inspection_id}/photos` (`multipart/form-data`: `file`, `defect_id` OR `item_id`, optional `caption`, supports `Idempotency-Key`) → `201` `photo` (`pho_...`).
  - `PATCH /v1/inspections/{inspection_id}/photos/{photo_id}` (`{ "caption", "sort_order" }`) → `200` updated `photo`.
  - `DELETE /v1/inspections/{inspection_id}/photos/{photo_id}` → deletes DB row + S3 object → `200` `{ "id": "pho_...", "object": "photo", "deleted": true }`.

## Acceptance Criteria
- [ ] Cover (1), Defect (6), and Item (4) photo uploads validate ownership, MIME, size (≤10 MB), and caps.
- [ ] `Idempotency-Key` prevents duplicate uploads on retries; presigned `image_url` resolves cleanly.
- [ ] Replacing cover photos or deleting photos/defects cleans up S3/MinIO objects and returns `{ id, object, deleted: true }`.
