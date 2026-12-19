# FE-04: Role-Scoped Inspections Dashboard & Create/Edit Inspection Forms

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-4-inspection-jobs.md](../../features/feature-4-inspection-jobs.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-01`, `BE-04`
- **Status:** `TODO`

## Goal
Build the role-scoped Inspections Dashboard using Stripe cursor pagination + `?expand[]=data.inspector`, and the Create / Edit Inspection Details form with `Idempotency-Key` protection.

## Scope & Implementation Tasks
- [ ] **Inspections Dashboard (`Inspections` tab — `GET /v1/inspections`):**
  - Debounced `search` bar (address or client name) + status chips (`All` | `Draft` | `In Progress` | `Completed`).
  - **Admin-Only Inspector Filter:** Fetches `GET /v1/users` (tagging inactive users as `Name (Inactive)`) and passes `?inspector=usr_...&expand[]=data.inspector` on dashboard queries.
  - Summary cards: `cover_photo_url` thumbnail, `property_address`, `client_name`, `inspection_date`, `status` pill, `progress` bar (`completed_items / total_items`), `defect_counts` dots, and (for Admin) expanded `inspector.name`.
  - Pull-to-refresh + cursor-based infinite scroll (`starting_after = lastItem.id` while `has_more === true`).
  - Floating `+ New Inspection` CTA + role-scoped **Delete** action (`DELETE /v1/inspections/{id}` expecting `{ deleted: true }`; shown to Admin on all cards, Inspector on `DRAFT` only).
- [ ] **Create / Edit Inspection Details Screen:**
  - Grouped fields: Property Details (`property_address`, Cover Photo slot, `property_type`, `year_built`, `sq_ft`), Conditions (`inspection_date`, `weather`, `utilities` toggles for `water`/`gas`/`electric`), Client Info (`client_name`, `client_email`, `client_phone`), Optional Agent Info (`agent_name`, `agent_email`, `agent_phone`).
  - Create sends `POST /v1/inspections` with `Idempotency-Key` and navigates directly to **Inspection Overview** (`FE-05`).
  - Edit uses `PATCH /v1/inspections/{id}` (including status changes / reopening `COMPLETED` → `IN_PROGRESS`).

## Acceptance Criteria
- [ ] Inspectors only see own reports and Delete on `DRAFT` only; Admins see all reports with expanded inspector names, Inspector filter, and Delete on any report.
- [ ] Cursor pagination (`starting_after`, `has_more`), search, and filters work seamlessly without duplicates.
- [ ] Creating an inspection uses `Idempotency-Key` and routes straight into Inspection Overview.
