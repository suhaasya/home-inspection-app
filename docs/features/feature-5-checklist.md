# Feature 5: Standard 10-Section Residential Checklist, Descriptors & Progress Tracking

## 1. Goal
Automatically snapshot a standardized 10-section residential inspection checklist whenever a new inspection is created, allow fast on-site status tapping, system descriptor tagging, section notes, ad-hoc custom items, and real-time section/overall progress tracking with strict Stripe API parity.

---

## 2. Database Schema (Flyway `V4__create_checklist_tables.sql`)

### `inspection_sections`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`sec_...`) |
| `inspection_id` | `VARCHAR(40)` | `NOT NULL REFERENCES inspections(id)` | Indexed |
| `section_key` | `VARCHAR(60)` | `NOT NULL` | e.g., `roof_attic`, `electrical` |
| `title` | `VARCHAR(120)` | `NOT NULL` | |
| `sort_order` | `INTEGER` | `NOT NULL` | 1..10 |
| `descriptor_schema_json` | `JSONB` | `NOT NULL DEFAULT '[]'` | Snapshotted descriptor groups/options |
| `descriptors_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | Selected tags |
| `notes` | `TEXT` | `NULL` | General section-level notes |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `updated` |

- **Unique Constraint:** `(inspection_id, section_key)`

### `inspection_items`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`itm_...`) |
| `section_id` | `VARCHAR(40)` | `NOT NULL REFERENCES inspection_sections(id)` | Indexed |
| `title` | `VARCHAR(160)` | `NOT NULL` | |
| `sort_order` | `INTEGER` | `NOT NULL` | |
| `status` | `VARCHAR(20)` | `NULL` | `NULL`, `INSPECTED`, `DEFICIENT`, `NOT_INSPECTED`, `NOT_PRESENT` |
| `not_inspected_reason` | `VARCHAR(500)` | `NULL` | Required when `status = 'NOT_INSPECTED'` |
| `is_custom` | `BOOLEAN` | `NOT NULL DEFAULT false` | `true` for inspector-added ad-hoc items |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `updated` |

---

## 3. Standard 10-Section Template (`checklist-v1.json`)
Bundled in `backend/src/main/resources/templates/checklist-v1.json` and snapshotted transactionally inside `POST /v1/inspections`:
1. `roof_attic` — Roof & Attic
2. `exterior_grounds` — Exterior & Grounds
3. `structure_foundation` — Structure & Foundation
4. `electrical` — Electrical
5. `hvac` — Heating & Cooling (HVAC)
6. `plumbing` — Plumbing
7. `interior` — Interior
8. `insulation_ventilation` — Insulation & Ventilation
9. `kitchen_appliances` — Kitchen & Appliances
10. `garage_outbuildings` — Garage / Outbuildings

---

## 4. Business Rules
- **Progress Calculation:** Checked when `status IS NOT NULL`; computed per section and overall.
- **Auto-Transition to `IN_PROGRESS`:** Any edit to a section, item, or custom item moves `DRAFT` → `IN_PROGRESS` and updates `inspections.updated_at`.
- **`NOT_INSPECTED` Reason:** Required non-blank `not_inspected_reason` (`400 invalid_request_error`, `param: "not_inspected_reason"`); cleared when status changes away.
- **`DEFICIENT` Sync:** Creating a defect (Feature 6) auto-sets `status = 'DEFICIENT'`.
- **Custom Items:** `is_custom = true` items can be added and deleted; deleting a standard item returns `400 invalid_request_error` (`code: "standard_item_protected"`).

---

## 5. REST API Contract (Stripe Parity)

### `GET /v1/inspections/{inspection_id}/sections` *(Authenticated, Scoped)*
- Supports `?expand[]=data.items`.
- **Response (`200 OK`):** Stripe `list` envelope (`object: "list"`, `url`, `has_more: false`, `data: [ inspection_section... ]` with `progress`, `defect_counts`, `has_notes`).

### `GET /v1/inspections/{inspection_id}/sections/{section_id}` *(Authenticated, Scoped)*
- Supports `?expand[]=items` (and `?expand[]=items.defects`, `?expand[]=items.photos`).
- **Response (`200 OK`):**
  ```json
  {
    "id": "sec_01J...",
    "object": "inspection_section",
    "inspection": "ins_01J...",
    "section_key": "roof_attic",
    "title": "Roof & Attic",
    "sort_order": 1,
    "descriptor_schema": [
      { "key": "roofing_material", "label": "Roofing Material", "multi_select": true, "options": ["Asphalt Shingle", "Metal", "Tile", "Flat/Membrane"] }
    ],
    "descriptors": { "roofing_material": ["Asphalt Shingle"] },
    "notes": "Viewed from eaves due to steep pitch.",
    "progress": { "completed_items": 3, "total_items": 5 },
    "items": [
      {
        "id": "itm_01J...",
        "object": "inspection_item",
        "section": "sec_01J...",
        "title": "Roof Coverings",
        "sort_order": 1,
        "status": "DEFICIENT",
        "not_inspected_reason": null,
        "is_custom": false,
        "defect_count": 1,
        "updated": 1764942300
      }
    ],
    "updated": 1764942300
  }
  ```

### `PATCH /v1/inspections/{inspection_id}/sections/{section_id}` *(Authenticated, Scoped)*
- **Request:** `{ "descriptors": { ... }, "notes": "..." }`
- **Response (`200 OK`):** Updated `inspection_section` object.

### `PATCH /v1/inspections/{inspection_id}/items/{item_id}` *(Authenticated, Scoped)*
- **Request:** `{ "status": "NOT_INSPECTED", "not_inspected_reason": "Snow cover on roof" }` (`status: null` unchecks).
- **Response (`200 OK`):** Updated `inspection_item` object (includes updated `section_progress`).

### `POST /v1/inspections/{inspection_id}/sections/{section_id}/items` *(Authenticated, Scoped, supports `Idempotency-Key`)*
- **Request:** `{ "title": "Second Water Heater" }`
- **Response (`201 Created`):** Created custom `inspection_item` (`is_custom: true`).

### `DELETE /v1/inspections/{inspection_id}/items/{item_id}` *(Authenticated, Scoped)*
- Only allowed when `is_custom == true`.
- **Response (`200 OK`):** `{ "id": "itm_...", "object": "inspection_item", "deleted": true }`.

---

## 6. Mobile UI Screens (NitroUI)
1. **Inspection Overview:** Header progress bar + **Review & PDF** CTA + ordered 10-section list with completion pills & defect badges.
2. **Section Detail:** Collapsible System Descriptors chips, 4-way quick-tap item statuses (`Insp` / `Def` / `N/I` / `N/P`) with `NOT_INSPECTED` reason sheet, `+ Add Custom Item`, Section Notes, and Prev/Next section buttons.

---

## 7. Acceptance Criteria
- [ ] Creating an inspection atomically snapshots all 10 sections (`sec_...`) and items (`itm_...`).
- [ ] First edit transitions `DRAFT` → `IN_PROGRESS`; `NOT_INSPECTED` requires `not_inspected_reason`.
- [ ] Custom items can be added (with `Idempotency-Key`) and deleted (`{ id, object, deleted: true }`); standard items return `400 standard_item_protected`.
