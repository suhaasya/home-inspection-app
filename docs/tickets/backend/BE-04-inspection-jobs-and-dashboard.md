# BE-04: Inspection Job CRUD, Role-Scoped Dashboard & Soft-Delete

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-4-inspection-jobs.md](../../features/feature-4-inspection-jobs.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-01`, `BE-02`
- **Status:** `DONE`

## Goal
Implement the Inspection Job domain model (`ins_...`), role-scoped cursor-paginated dashboard API with `?expand[]=data.inspector`, status lifecycle, and soft-delete ownership rules with strict Stripe API parity.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V3__create_inspections_table.sql`):**
  - Create `inspections` (`id VARCHAR(40) PK` `ins_...`, `inspector_id VARCHAR(40) FK users`, `status`, `property_address`, `property_type`, `year_built`, `sq_ft`, `cover_photo_storage_key`, `inspection_date`, `weather`, `utilities_json` JSONB, `client_name`, `client_email`, `client_phone`, `agent_name`, `agent_email`, `agent_phone`, `pdf_storage_key`, `pdf_generated_at`, `deleted_at`, `created_at`, `updated_at`).
  - Add partial indexes on `(inspector_id, id DESC)` and `(status, id DESC)` `WHERE deleted_at IS NULL`.
- [ ] **Ownership & Authorization Helper (`inspections/`):**
  - `InspectionAccessService.requireAccess(inspectionId, currentUser)`: returns `404 resource_missing` if absent/soft-deleted; allows `ADMIN` on any report; allows `INSPECTOR` only when `inspector_id == currentUser.id` (`403 permission_error` otherwise).
- [ ] **REST Endpoints (Stripe Parity):**
  - `GET /v1/inspections` *(Authenticated)*:
    - Always filters `deleted_at IS NULL`; cursor pagination (`limit`, `starting_after`, `ending_before`) returning Stripe `list` envelope.
    - Supports `search` (address/client), `status`, `inspector` (`usr_...`, Admin only), and `?expand[]=data.inspector`.
    - Returns `inspection` objects with `inspector` (string ID or expanded `user`), presigned `cover_photo_url`, `progress`, `defect_counts`, and Unix epoch `created`/`updated`.
  - `POST /v1/inspections` *(Authenticated, supports `Idempotency-Key` & `?expand[]=inspector`)*:
    - Permanently sets `inspector_id = currentUser.id`, `status = DRAFT`, defaults `inspection_date` & `utilities`.
  - `GET /v1/inspections/{id}` *(Scoped, supports `?expand[]=inspector&expand[]=sections`)* → `200` `inspection`.
  - `PATCH /v1/inspections/{id}` *(Scoped)* → partial update of metadata and/or `status` (editable even when `COMPLETED`).
  - `DELETE /v1/inspections/{id}` *(Scoped)*:
    - `ADMIN`: soft-deletes any report; `INSPECTOR`: soft-deletes own `DRAFT` only (`403 non_draft_delete_forbidden` otherwise).
    - Returns `200 OK` `{ "id": "ins_...", "object": "inspection", "deleted": true }`.

## Acceptance Criteria
- [ ] Inspectors only list/view/edit own non-deleted reports and soft-delete only own `DRAFT` reports.
- [ ] Admins list/filter all reports (including deactivated inspectors), expand `data.inspector`, and soft-delete any report.
- [ ] Cursor pagination, `Idempotency-Key`, `?expand[]=...`, and Stripe `{ deleted: true }` responses work cleanly.
