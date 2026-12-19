# BE-05: 10-Section Checklist Snapshotting, Descriptors, Custom Items & Progress

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-5-checklist.md](../../features/feature-5-checklist.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-04`
- **Status:** `TODO`

## Goal
Bundle the standard 10-section residential inspection template, snapshot it atomically (`sec_...`, `itm_...`) whenever a new inspection is created, and expose Stripe-parity endpoints for descriptors/notes, item statuses, custom items, and progress tracking.

## Scope & Implementation Tasks
- [ ] **Flyway Migration (`V4__create_checklist_tables.sql`):**
  - Create `inspection_sections` (`id VARCHAR(40) PK` `sec_...`, `inspection_id VARCHAR(40) FK`, `section_key`, `title`, `sort_order`, `descriptor_schema_json` JSONB, `descriptors_json` JSONB, `notes`, `updated_at`; unique `(inspection_id, section_key)`).
  - Create `inspection_items` (`id VARCHAR(40) PK` `itm_...`, `section_id VARCHAR(40) FK`, `title`, `sort_order`, `status`, `not_inspected_reason`, `is_custom`, `updated_at`).
- [ ] **Bundled Template (`resources/templates/checklist-v1.json`):**
  - Author complete v1 10-section residential checklist (items + `descriptor_schema` multi-select tag options) and snapshot transactionally inside `POST /v1/inspections`.
- [ ] **Business Rules (`inspections/`):**
  - Any section edit, item edit, or custom item addition transitions `DRAFT` → `IN_PROGRESS` and bumps `inspections.updated_at`.
  - `status = NOT_INSPECTED` requires non-blank `not_inspected_reason` (`400 invalid_request_error`, `param: "not_inspected_reason"`); changing away clears it.
  - Only `is_custom = true` items can be deleted (`400 standard_item_protected` for standard items).
  - Wire live progress (`completed_items`, `total_items`) into Dashboard & Inspection Detail DTOs.
- [ ] **REST Endpoints (Authenticated, Scoped, Stripe Parity):**
  - `GET /v1/inspections/{inspection_id}/sections` *(supports `?expand[]=data.items`)* → Stripe `list` of 10 `inspection_section` objects.
  - `GET /v1/inspections/{inspection_id}/sections/{section_id}` *(supports `?expand[]=items`, `?expand[]=items.defects`, `?expand[]=items.photos`)* → `inspection_section` object.
  - `PATCH /v1/inspections/{inspection_id}/sections/{section_id}` → update `descriptors` / `notes`.
  - `PATCH /v1/inspections/{inspection_id}/items/{item_id}` → update `status` & `not_inspected_reason`, returning updated `inspection_item` + `section_progress`.
  - `POST /v1/inspections/{inspection_id}/sections/{section_id}/items` *(supports `Idempotency-Key`)* → `201` custom `inspection_item` (`itm_...`).
  - `DELETE /v1/inspections/{inspection_id}/items/{item_id}` → `200 OK` `{ "id": "itm_...", "object": "inspection_item", "deleted": true }`.

## Acceptance Criteria
- [ ] Creating an inspection atomically snapshots all 10 sections (`sec_...`) and items (`itm_...`).
- [ ] First edit auto-transitions `DRAFT` → `IN_PROGRESS`; `NOT_INSPECTED` enforces `not_inspected_reason`.
- [ ] Custom items support `Idempotency-Key` creation and `{ deleted: true }` deletion; standard items return `400 standard_item_protected`.
