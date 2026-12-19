# Feature 4: Inspection Job CRUD, Role-Scoped Dashboard & Soft-Delete

## 1. Goal
Provide the core Inspection Job lifecycle: creating/editing property & client metadata, viewing a role-scoped cursor-paginated dashboard, tracking inspection status, and enforcing soft-delete and ownership rules with strict Stripe API parity.

---

## 2. Database Schema (Flyway `V3__create_inspections_table.sql`)

### `inspections`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`ins_...`) |
| `inspector_id` | `VARCHAR(40)` | `NOT NULL REFERENCES users(id)` | Permanently set to creator (`currentUser.id`); no reassignment in v1 |
| `status` | `VARCHAR(20)` | `NOT NULL DEFAULT 'DRAFT'` | `DRAFT`, `IN_PROGRESS`, `COMPLETED` |
| `property_address` | `VARCHAR(300)` | `NOT NULL` | |
| `property_type` | `VARCHAR(30)` | `NULL` | `SINGLE_FAMILY`, `CONDO`, `TOWNHOUSE`, `MULTI_FAMILY`, `OTHER` |
| `year_built` | `INTEGER` | `NULL` | 1700–current year+1 |
| `sq_ft` | `INTEGER` | `NULL` | > 0 |
| `cover_photo_storage_key` | `VARCHAR(512)` | `NULL` | `inspections/{id}/cover/{id}.{ext}` |
| `inspection_date` | `DATE` | `NOT NULL` | `"YYYY-MM-DD"`, defaults to today |
| `weather` | `VARCHAR(120)` | `NULL` | |
| `utilities_json` | `JSONB` | `NOT NULL DEFAULT '{}'` | `{ "water": "ON", "gas": "ON", "electric": "ON" }` (`ON` \| `OFF` \| `NOT_APPLICABLE`) |
| `client_name` | `VARCHAR(120)` | `NOT NULL` | |
| `client_email` | `VARCHAR(255)` | `NULL` | |
| `client_phone` | `VARCHAR(40)` | `NULL` | |
| `agent_name` | `VARCHAR(120)` | `NULL` | Optional |
| `agent_email` | `VARCHAR(255)` | `NULL` | Optional |
| `agent_phone` | `VARCHAR(40)` | `NULL` | Optional |
| `pdf_storage_key` | `VARCHAR(512)` | `NULL` | Feature 8 |
| `pdf_generated_at` | `TIMESTAMPTZ` | `NULL` | Feature 8 (Unix epoch) |
| `deleted_at` | `TIMESTAMPTZ` | `NULL` | Soft delete timestamp |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `created` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `updated` |

**Indexes:**
- `idx_inspections_inspector_active` on `(inspector_id, id DESC) WHERE deleted_at IS NULL`
- `idx_inspections_status_active` on `(status, id DESC) WHERE deleted_at IS NULL`

---

## 3. Business Rules & Permissions
- **Ownership:** Always `inspector_id = currentUser.id` on creation.
- **Read / Edit:** `INSPECTOR` accesses only own non-deleted reports (`403 permission_error` otherwise); `ADMIN` accesses all non-deleted reports (including deactivated inspectors').
- **Soft Delete:** `ADMIN` can soft-delete any report; `INSPECTOR` can soft-delete only own `DRAFT` reports (`403 permission_error`, `code: "non_draft_delete_forbidden"` otherwise).
- **Status Lifecycle:** Starts `DRAFT` → auto `IN_PROGRESS` on first checklist/defect edit → manual `COMPLETED` (or on PDF generation). `COMPLETED` reports remain editable and reopenable.

---

## 4. REST API Contract (Stripe Parity)

### `GET /v1/inspections` *(Authenticated)*
- **Query Params:** `search` (address or client name), `status`, `inspector` (Admin only, `usr_...`), `limit` (default `20`, max `100`), `starting_after`, `ending_before`, `expand[]=data.inspector`.
- **Response (`200 OK`):** Stripe `list` envelope:
  ```json
  {
    "object": "list",
    "url": "/v1/inspections",
    "has_more": true,
    "data": [
      {
        "id": "ins_01JFW9X2K8M3N4P5Q6R7S8T9V3",
        "object": "inspection",
        "status": "IN_PROGRESS",
        "property_address": "742 Evergreen Terrace, Springfield",
        "property_type": "SINGLE_FAMILY",
        "inspection_date": "2026-12-05",
        "client_name": "Homer Simpson",
        "inspector": "usr_01J...",
        "cover_photo_url": "https://presigned-or-null",
        "progress": { "completed_items": 18, "total_items": 48 },
        "defect_counts": { "safety_hazard": 1, "major": 2, "minor": 4, "monitor": 1 },
        "created": 1764942000,
        "updated": 1764942300
      }
    ]
  }
  ```
  *(With `?expand[]=data.inspector`, `inspector` is expanded into the full `user` object.)*

### `POST /v1/inspections` *(Authenticated, supports `Idempotency-Key` & `expand[]`)*
- **Request:** `snake_case` metadata (`property_address` & `client_name` required; `inspection_date` defaults to today; `utilities` defaults to all `ON`).
- **Response (`201 Created`):** Full `inspection` object.

### `GET /v1/inspections/{id}` *(Authenticated, Scoped)*
- Supports `?expand[]=inspector&expand[]=sections`.
- **Response (`200 OK`):** Full `inspection` object with presigned `cover_photo_url` and `pdf_url`.

### `PATCH /v1/inspections/{id}` *(Authenticated, Scoped)*
- Partial update of any metadata fields or `status`.
- **Response (`200 OK`):** Updated `inspection` object.

### `DELETE /v1/inspections/{id}` *(Authenticated, Scoped)*
- **Response (`200 OK`):**
  ```json
  {
    "id": "ins_01JFW9X2K8M3N4P5Q6R7S8T9V3",
    "object": "inspection",
    "deleted": true
  }
  ```

---

## 5. Mobile UI Screens (NitroUI)
1. **Inspections Dashboard:** Search bar, status chips (`All` | `Draft` | `In Progress` | `Completed`), Admin-only Inspector filter (fetches with `?expand[]=data.inspector`), cursor-paginated infinite scroll (`starting_after`), pull-to-refresh, `+ New Inspection` FAB, role-scoped Delete action.
2. **Create / Edit Inspection Details:** Property details, cover photo slot, conditions/utilities, client info, optional agent info; creating sends an `Idempotency-Key` and routes to Inspection Overview.

---

## 6. Acceptance Criteria
- [ ] Inspectors only see/edit their own reports and can soft-delete only own `DRAFT` reports.
- [ ] Admins see/filter/edit/soft-delete all non-deleted reports across active & inactive inspectors.
- [ ] Cursor pagination (`limit`, `starting_after`, `has_more`) and `?expand[]=inspector` / `?expand[]=data.inspector` work cleanly.
- [ ] `DELETE /v1/inspections/{id}` returns `{ id, object: "inspection", deleted: true }` and excludes the report from all subsequent queries.
