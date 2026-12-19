# FE-06: Defect Editor, Comment Library Picker & Admin Library Manager

- **Track:** Frontend / Mobile (NitroUI + TypeScript)
- **Feature Spec:** [feature-6-defects-and-library.md](../../features/feature-6-defects-and-library.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-05`, `BE-06`
- **Status:** `TODO`

## Goal
Build the Defect Editor (4 color-coded severities, `Idempotency-Key` creation, `?expand[]=data.photos`), Comment Library Picker modal with Replace/Append handling, and Admin Comment Library Manager (`/v1/comment_snippets`).

## Scope & Implementation Tasks
- [ ] **Item Defects List (`GET /v1/inspections/{id}/defects?item={item_id}&expand[]=data.photos`):**
  - Displays all `0..N` defects for a checklist item with severity stripe, `title`, `location`, photo count, and `+ Add Defect`.
- [ ] **Defect Editor Screen:**
  - **Insert from Comment Library** button at top.
  - 4 color-coded severity pills (`SAFETY_HAZARD` Red, `MAJOR` Orange, `MINOR` Amber, `MONITOR` Blue).
  - Fields: `title`, `location`, `description`, `recommendation`, plus Attached Photos strip (`FE-07`).
  - Save (`POST .../items/{item_id}/defects` with `Idempotency-Key` or `PATCH .../defects/{defect_id}`) updates parent item to `DEFICIENT` locally; Delete (`DELETE .../defects/{defect_id}`) with confirmation.
- [ ] **Comment Library Picker Modal (`GET /v1/comment_snippets`):**
  - Defaults `section_key` to current section, with **All Sections** toggle, debounced `search`, and cursor pagination (`starting_after`, `has_more`).
  - Tapping a snippet fills empty fields immediately, or prompts (`Replace All` | `Append to Description & Recommendation` | `Cancel`) if text already exists.
- [ ] **Admin Comment Library Manager (`Admin -> Comment Library`):**
  - Section filter, search, cursor-paginated list, and Create (`Idempotency-Key`) / Edit / Delete snippet flows.

## Acceptance Criteria
- [ ] Inspectors can CRUD defects on own items (auto-updating item status to `DEFICIENT`) and search/insert/append snippets from the Comment Library.
- [ ] Admins can CRUD shared snippets via `/v1/comment_snippets`; Inspectors only see read/insert UI.
- [ ] Cursor pagination and `Idempotency-Key` work cleanly across defects and snippets.
