# Feature 7: Photo Capture, On-Device Compression, Annotation & Cloud Storage

## 1. Goal
Allow inspectors to capture photos via in-app camera or gallery, annotate them on-device (arrows, circles/boxes, crop, caption), flatten and compress them into lightweight JPEGs, and upload them securely to private S3/MinIO storage linked to the inspection cover, defects, or checklist items — with strict Stripe API parity.

---

## 2. Database Schema (Flyway `V6__create_photos_table.sql`)

### `photos`
| Column | Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(40)` | `PRIMARY KEY` | Prefixed ULID (`pho_...`) |
| `inspection_id` | `VARCHAR(40)` | `NOT NULL REFERENCES inspections(id) ON DELETE CASCADE` | Indexed |
| `defect_id` | `VARCHAR(40)` | `NULL REFERENCES defects(id) ON DELETE CASCADE` | Indexed |
| `item_id` | `VARCHAR(40)` | `NULL REFERENCES inspection_items(id) ON DELETE CASCADE` | Indexed |
| `storage_key` | `VARCHAR(512)` | `NOT NULL` | `inspections/{inspection_id}/photos/{id}.jpg` |
| `caption` | `VARCHAR(250)` | `NULL` | Editable metadata shown under photo in PDF |
| `sort_order` | `INTEGER` | `NOT NULL DEFAULT 0` | |
| `file_size_bytes` | `BIGINT` | `NOT NULL` | |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Unix epoch `created` |

- **Check Constraint:** `(defect_id IS NOT NULL AND item_id IS NULL) OR (defect_id IS NULL AND item_id IS NOT NULL)`
- **Cover Photo:** Stored on `inspections.cover_photo_storage_key` (1 per inspection).

---

## 3. On-Device Processing & Server Validation
- **On-Device Flattening & Compression:** Burn crop + arrows/circles/boxes directly into the bitmap, normalize EXIF orientation, resize longest edge to **≤1600 px**, encode as **JPEG (~80% quality)**.
- **Server Validation & Caps:**
  - Allowed MIME types: `image/jpeg`, `image/png`, `image/webp`; max size **10 MB** (`400 invalid_request_error`, `code: "file_too_large"` / `"invalid_file_type"`).
  - Caps: 1 Cover Photo per inspection (replaces old S3 object), max **6** photos per defect, max **4** informational photos per checklist item (`400 invalid_request_error`, `code: "photo_limit_exceeded"`).
  - Every photo response includes a freshly signed **15-minute presigned GET URL** (`image_url`).
  - Uploads, caption/order edits, and deletions bump `inspections.updated_at`.

---

## 4. REST API Contract (Stripe Parity)

### Cover Photo
- `POST /v1/inspections/{inspection_id}/cover_photo` *(Authenticated, Scoped, `multipart/form-data`: `file`, supports `Idempotency-Key`)*
  - **Response (`200 OK`):** Updated `inspection` object (with fresh `cover_photo_url`).
- `DELETE /v1/inspections/{inspection_id}/cover_photo` *(Authenticated, Scoped)*
  - **Response (`200 OK`):** `{ "id": "ins_...", "object": "cover_photo", "deleted": true }`.

### Defect & Informational Item Photos
- `POST /v1/inspections/{inspection_id}/photos` *(Authenticated, Scoped, `multipart/form-data`, supports `Idempotency-Key`)*
  - Parts: `file` (required), `defect_id` OR `item_id` (mutually exclusive), `caption` (optional, max 250 chars).
  - **Response (`201 Created`):**
    ```json
    {
      "id": "pho_01J...",
      "object": "photo",
      "inspection": "ins_01J...",
      "defect": "def_01J...",
      "item": null,
      "image_url": "https://presigned-get-url...",
      "caption": "Cracked shingle near chimney flashing",
      "sort_order": 0,
      "file_size_bytes": 248190,
      "created": 1764942600
    }
    ```
- `PATCH /v1/inspections/{inspection_id}/photos/{photo_id}` *(Authenticated, Scoped)*
  - Request: `{ "caption": "...", "sort_order": 1 }` → `200 OK` updated `photo`.
- `DELETE /v1/inspections/{inspection_id}/photos/{photo_id}` *(Authenticated, Scoped)*
  - Deletes DB row + S3 object → `200 OK` `{ "id": "pho_...", "object": "photo", "deleted": true }`.

---

## 5. Mobile UI Screens (NitroUI)
1. **Capture/Pick Sheet:** `Take Photo` | `Choose from Gallery` via Nitro Modules on Inspection Details (Cover), Defect Editor (up to 6), and Section Detail Item row (up to 4).
2. **Photo Annotation Screen:** Touch canvas for Arrow, Circle, Box, Crop, Color (Red/Yellow/White), Undo/Reset, Caption input, and `Save & Upload` (sends `Idempotency-Key`; retains local flattened JPEG on failure for safe Retry).
3. **Photo Lightbox Modal:** Full-screen viewer with inline caption edit and Delete.

---

## 6. Acceptance Criteria
- [ ] Camera/gallery capture, on-device annotation flattening, and ≤1600px JPEG compression work on iOS & Android.
- [ ] Backend enforces ownership, MIME/size limits, and 1/6/4 photo caps, returning Stripe `photo` objects (`pho_...`) with presigned `image_url`.
- [ ] `Idempotency-Key` prevents duplicate photo uploads on shaky mobile retries.
- [ ] Replacing a cover photo or deleting a photo cleans up S3/MinIO objects and returns `{ id, object, deleted: true }`.
