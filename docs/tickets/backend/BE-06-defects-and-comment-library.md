# BE-06: Defect Logging (4 Severity Levels) & Reusable Comment Library

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-6-defects-and-library.md](../../features/feature-6-defects-and-library.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-05`
- **Status:** `TODO`

## Goal
Implement defect CRUD (`def_...`) against checklist items with automatic `DEFICIENT` status synchronization, plus a pre-seeded cursor-paginated Reusable Comment Library (`snp_...`) with Admin-only write access and strict Stripe API parity.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V5__create_defects_and_snippets.sql`):**
  - Create `defects` (`id VARCHAR(40) PK` `def_...`, `item_id VARCHAR(40) FK ON DELETE CASCADE`, `severity`, `title`, `location`, `description`, `recommendation`, `sort_order`, `created_at`, `updated_at`).
  - Create `comment_snippets` (`id VARCHAR(40) PK` `snp_...`, `section_key`, `title`, `default_severity`, `description`, `recommendation`, `created_by VARCHAR(40) FK users`, `created_at`, `updated_at`).
  - Seed ~35 realistic residential defect snippets across all 10 sections covering all 4 severities.
- [ ] **Defect Service (`defects/`):**
  - On creation: atomically set `inspection_items.status = 'DEFICIENT'` (clearing `not_inspected_reason`), transition parent `DRAFT` → `IN_PROGRESS` if needed, and bump `inspections.updated_at`.
  - Wire live `defect_counts` (`safety_hazard`, `major`, `minor`, `monitor`) into Dashboard & Section DTOs; hook S3 photo cleanup on defect delete (`BE-07`).
- [ ] **REST Endpoints — Defects (Authenticated, Scoped, Stripe Parity):**
  - `GET /v1/inspections/{inspection_id}/defects` — cursor-paginated Stripe `list`, filterable by `section`, `item`, `severity`, supports `?expand[]=data.photos`.
  - `POST /v1/inspections/{inspection_id}/items/{item_id}/defects` *(supports `Idempotency-Key`)* → `201` `defect` object (`def_...`).
  - `PATCH /v1/inspections/{inspection_id}/defects/{defect_id}` → `200` updated `defect`.
  - `DELETE /v1/inspections/{inspection_id}/defects/{defect_id}` → `200` `{ "id": "def_...", "object": "defect", "deleted": true }`.
- [ ] **REST Endpoints — Comment Library (Stripe Parity):**
  - `GET /v1/comment_snippets` *(Admin & Inspector)* — cursor-paginated Stripe `list` (`limit`, `starting_after`, `ending_before`), filterable by `section_key`, `severity`, `search`, supports `?expand[]=data.created_by`.
  - `POST /v1/comment_snippets` *(Admin Only, supports `Idempotency-Key`)* → `201` `comment_snippet` (`snp_...`).
  - `PATCH /v1/comment_snippets/{id}` *(Admin Only)* → `200` updated `comment_snippet`.
  - `DELETE /v1/comment_snippets/{id}` *(Admin Only)* → `200` `{ "id": "snp_...", "object": "comment_snippet", "deleted": true }`.

## Acceptance Criteria
- [ ] Flyway seeds ~35 realistic snippets (`snp_...`) across all 10 sections.
- [ ] Creating a defect (`def_...`) auto-sets item to `DEFICIENT` and parent inspection to `IN_PROGRESS`.
- [ ] Cursor pagination, `Idempotency-Key`, `?expand[]=data.photos`, and `{ deleted: true }` responses work cleanly.
- [ ] Inspectors receive `403 permission_error` on `/v1/comment_snippets` write endpoints.
