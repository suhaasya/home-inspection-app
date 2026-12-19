# FE-07: Native Camera/Gallery Capture, On-Device Annotation Canvas & Compression

- **Track:** Frontend / Mobile (NitroUI + TypeScript + Nitro Modules)
- **Feature Spec:** [feature-7-photos-and-annotation.md](../../features/feature-7-photos-and-annotation.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-06`, `BE-07`
- **Status:** `TODO`

## Goal
Implement native camera & photo gallery capture, an interactive on-device annotation canvas (arrows, circles/boxes, crop, caption), on-device flattening & JPEG compression (≤1600px, ~80% quality), and `Idempotency-Key` multipart uploads for Cover Photos, Defects (max 6), and Informational Item Photos (max 4).

## Scope & Implementation Tasks
- [ ] **Native Nitro Modules (`mobile/nitrogen/` — Swift & Kotlin):**
  - `MediaPicker.nitro.ts`: Native camera & photo gallery pickers with graceful permission handling.
  - `ImageProcessor.nitro.ts`: Flattens crop + vector annotations (arrows, circles, rectangles, stroke color) onto bitmap, normalizes EXIF orientation, resizes longest edge to **≤1600 px**, encodes **JPEG (~80% quality)**, returns local URI + byte size.
- [ ] **Photo Annotation Screen (`src/features/photos/PhotoAnnotationScreen.tsx`):**
  - Touch-drag canvas for **Arrow**, **Circle**, **Box**, **Crop**; Color swatches (Red/Yellow/White); **Undo / Reset**; **Caption** input (max 250 chars).
  - `Save & Upload`: flattens via `ImageProcessor`, generates a stable `Idempotency-Key` for this upload attempt, and sends multipart `POST /v1/inspections/{id}/cover_photo` or `POST /v1/inspections/{id}/photos` (`file`, `defect_id` OR `item_id`, `caption`) with progress indicator.
  - On failure: keeps local flattened JPEG + same `Idempotency-Key` so tapping **Retry** never re-annotates or creates duplicates.
- [ ] **Attachment Entry Points & Caps:**
  - Inspection Details Cover Photo (1), Defect Editor photo strip (max 6), Section Detail item camera badge (max 4).
- [ ] **Photo Lightbox Modal:**
  - Full-screen viewer (`image_url`) with inline `caption` edit (`PATCH /v1/inspections/{id}/photos/{photo_id}`) and Delete (`DELETE .../photos/{photo_id}`).

## Acceptance Criteria
- [ ] Camera, gallery, on-device annotation flattening, and ≤1600px JPEG compression work on both iOS and Android.
- [ ] Failed uploads retry safely using the cached flattened JPEG and same `Idempotency-Key`.
- [ ] Cover (1), Defect (6), and Item (4) caps, caption editing, and deletion work end-to-end.
