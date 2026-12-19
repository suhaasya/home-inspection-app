# Feature 6: Defect Logging & Reusable Comment Library

## 1. Goal
Enable inspectors to log structured, severity-ranked defects against any checklist item—accelerated by a pre-seeded, searchable Reusable Comment Library that Admins manage across the company, with strict Stripe API parity.

---

## 2. Database Schema (Flyway `V5__create_defects_and_snippets.sql`)

### `defects`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`def_...`) |
| `item_id` | `VARCHAR(40)` | `NOT NULL REFERENCES inspection_items(id) ON DELETE CASCADE` | Indexed |
| `severity` | `VARCHAR(20)` | `NOT NULL` | `SAFETY_HAZARD`, `MAJOR`, `MINOR`, `MONITOR` |
| `title` | `VARCHAR(160)` | `NOT NULL` | |
| `location` | `VARCHAR(160)` | `NULL` | |
| `description` | `TEXT` | `NOT NULL` | |
| `recommendation` | `TEXT` | `NOT NULL` | |
| `sort_order` | `INTEGER` | `NOT NULL DEFAULT 0` | |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `created` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `updated` |

### `comment_snippets`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`snp_...`) |
| `section_key` | `VARCHAR(60)` | `NOT NULL` | One of 10 standard `section_key`s or `general` |
| `title` | `VARCHAR(160)` | `NOT NULL` | |
| `default_severity` | `VARCHAR(20)` | `NOT NULL` | `SAFETY_HAZARD`, `MAJOR`, `MINOR`, `MONITOR` |
| `description` | `TEXT` | `NOT NULL` | |
| `recommendation` | `TEXT` | `NOT NULL` | |
| `created_by` | `VARCHAR(40)` | `NULL REFERENCES users(id)` | `NULL` for seeded snippets; expandable via `?expand[]=created_by` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `created` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `updated` |

**Seed Data:** Flyway seeds ~35 realistic residential snippets distributed across all 10 sections.

---

## 3. Severity Levels & Business Rules
- **Severities:** `SAFETY_HAZARD` (`#DC2626`, in Executive Summary), `MAJOR` (`#EA580C`, in Executive Summary), `MINOR` (`#CA8A04`), `MONITOR` (`#2563EB`).
- **Auto-Status Sync:** Creating a defect auto-sets `inspection_items.status = 'DEFICIENT'` and parent `inspections.status = 'IN_PROGRESS'` if still `DRAFT`.
- **Copy-by-Value Snippets:** Editing or deleting a snippet never alters existing defects.
- **Permissions:** Defects follow parent inspection ownership; `comment_snippets` is readable by both roles and writable by `ADMIN` only.

---

## 4. REST API Contract (Stripe Parity)

### Defects
- `GET /v1/inspections/{inspection_id}/defects` *(Authenticated, Scoped)*
  - Query params: `section`, `item`, `severity`, `limit`, `starting_after`, `ending_before`, `expand[]=data.photos`.
  - Returns Stripe `list` envelope of `defect` objects.
- `POST /v1/inspections/{inspection_id}/items/{item_id}/defects` *(Authenticated, Scoped, supports `Idempotency-Key`)*
  - Request: `{ "severity", "title", "location", "description", "recommendation" }`
  - Response (`201 Created`):
    ```json
    {
      "id": "def_01J...",
      "object": "defect",
      "inspection": "ins_01J...",
      "item": "itm_01J...",
      "severity": "SAFETY_HAZARD",
      "title": "Missing GFCI protection",
      "location": "Master Bathroom",
      "description": "...",
      "recommendation": "...",
      "photos": [],
      "created": 1764942300,
      "updated": 1764942300
    }
    ```
- `PATCH /v1/inspections/{inspection_id}/defects/{defect_id}` *(Authenticated, Scoped)* → `200 OK` updated `defect`.
- `DELETE /v1/inspections/{inspection_id}/defects/{defect_id}` *(Authenticated, Scoped)* → deletes defect + S3 photos → `200 OK` `{ "id": "def_...", "object": "defect", "deleted": true }`.

### Comment Library
- `GET /v1/comment_snippets` *(Authenticated: Admin & Inspector)*
  - Query params: `section_key`, `severity`, `search`, `limit`, `starting_after`, `ending_before`, `expand[]=data.created_by`.
  - Returns Stripe `list` envelope of `comment_snippet` objects (`id: "snp_..."`, `object: "comment_snippet"`, ...).
- `POST /v1/comment_snippets` *(Admin Only, supports `Idempotency-Key`)* → `201 Created` `comment_snippet`.
- `PATCH /v1/comment_snippets/{id}` *(Admin Only)* → `200 OK` updated `comment_snippet`.
- `DELETE /v1/comment_snippets/{id}` *(Admin Only)* → `200 OK` `{ "id": "snp_...", "object": "comment_snippet", "deleted": true }`.

---

## 5. Mobile UI Screens (NitroUI)
1. **Defect Editor:** Insert from Comment Library button, 4 color-coded severity pills, Title/Location/Description/Recommendation, Attached Photos strip, Save (with `Idempotency-Key`) & Delete.
2. **Comment Library Picker Modal:** Defaults to current `section_key` with **All Sections** toggle + instant search; prompts Replace vs Append when fields already contain text.
3. **Comment Library Manager (`Admin -> Comment Library`):** Section filter, search, cursor-paginated list, Create/Edit/Delete snippets.

---

## 6. Acceptance Criteria
- [ ] Flyway seeds ~35 realistic residential snippets (`snp_...`) across all 10 sections.
- [ ] Creating a defect (`def_...`) auto-sets item status to `DEFICIENT` and parent inspection to `IN_PROGRESS`.
- [ ] Cursor pagination, `Idempotency-Key`, `?expand[]=data.photos`, and Stripe deletion objects work cleanly.
- [ ] Admins can CRUD shared snippets; Inspectors receive `403 permission_error` on snippet writes.
