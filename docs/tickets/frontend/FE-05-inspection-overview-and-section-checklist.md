# FE-05: Inspection Overview & 10-Section Checklist Detail Screens

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-5-checklist.md](../../features/feature-5-checklist.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-04`, `BE-05`
- **Status:** `TODO`

## Goal
Build the 10-section Inspection Overview screen and Section Detail screen using Stripe-parity endpoints (`/v1/inspections/{id}/sections`, `?expand[]=items`, `Idempotency-Key` on custom items), fast optimistic status tapping, system descriptor chips, and `NOT_INSPECTED` reason sheet.

## Scope & Implementation Tasks
- [ ] **Inspection Overview (`GET /v1/inspections/{id}/sections`):**
  - Header summary: `property_address`, `status` pill, `Edit Details` button, overall completion bar (`completed_items / total_items`), and **Review & PDF** CTA (`FE-08`).
  - Ordered list of all 10 `inspection_section` items from `data[]` with completion pills, `has_notes` icon, and `defect_counts` badges.
- [ ] **Section Detail (`GET /v1/inspections/{id}/sections/{section_id}?expand[]=items`):**
  - **System Descriptors Card (Collapsible):** Renders groups from `descriptor_schema` with multi-select chips; persists via `PATCH .../sections/{section_id}`.
  - **Checklist Items List:**
    - 4 one-tap status pills (`Insp` / `Def` / `N/I` / `N/P`; tapping active pill sends `status: null`) via `PATCH .../items/{item_id}` with optimistic update & rollback on error.
    - Tapping `N/I` opens **Not Inspected Reason Sheet** (quick-pick chips + custom text; enforces non-blank `not_inspected_reason`).
    - Tapping `Def` saves `DEFICIENT` and offers a dismissible prompt to open the Defect Editor.
    - Camera icon for informational item photos (`FE-07`) and `+ Defect` / `N Defects` pill (`FE-06`).
  - **Custom Ad-Hoc Items:** `+ Add Custom Item` (`POST .../sections/{section_id}/items` with `Idempotency-Key`); Delete icon shown only when `is_custom === true` (`DELETE .../items/{item_id}`).
  - **Section Notes:** Auto-saved on blur (`PATCH .../sections/{section_id}`).
  - **Footer Navigation:** `Previous Section` / `Next Section` buttons.

## Acceptance Criteria
- [ ] Inspection Overview shows all 10 snapshotted sections with live progress and defect badges.
- [ ] Item status tapping, `NOT_INSPECTED` reason enforcement, descriptor tags, and section notes work smoothly.
- [ ] Custom items can be added (idempotently) and deleted while standard items remain protected.
