# Feature Map for Testing & User Navigation

Single reference for how `ADMIN` and `INSPECTOR` users navigate the mobile app and what to verify per feature. Until the mobile app ships, use [§3 Backend smoke](#3-backend-smoke-until-mobile-ships) for API-level regression.

---

## 1. Navigation Graph

```text
App Launch
 ├── Unauthenticated ──▶ Login Screen
 ├── must_change_password = true ──▶ Force Change Password Gate (blocks tabs; Logout allowed)
 └── Authenticated
      ├── Tab: Inspections (Admin & Inspector)
      │    ├── Inspections Dashboard  [Admin: + Inspector filter, Delete any | Inspector: own only, Delete DRAFT only]
      │    │    ├── + New Inspection ──▶ Create Inspection Details ──▶ Inspection Overview
      │    │    └── Tap Card ──▶ Inspection Overview
      │    │         ├── Edit Details ──▶ Edit Inspection Details (Cover Photo ──▶ Photo Annotation)
      │    │         ├── Tap Section (1..10) ──▶ Section Detail
      │    │         │    ├── System Descriptors (multi-select chips)
      │    │         │    ├── Item Status (Insp / Def / N/I ──▶ Reason Sheet / N/P)
      │    │         │    ├── Item Camera (≤4) ──▶ Capture/Pick ──▶ Photo Annotation
      │    │         │    ├── + Defect / N Defects ──▶ Defect Editor
      │    │         │    │    ├── Insert Snippet ──▶ Comment Library Picker
      │    │         │    │    └── Photos (≤6) ──▶ Capture/Pick ──▶ Photo Annotation / Lightbox
      │    │         │    └── + Add Custom Item / Delete Custom Item
      │    │         └── Review & PDF ──▶ Report Preview & PDF Share
      │    │              ├── Generate / Regenerate PDF (async polling)
      │    │              ├── View PDF (native QuickLook / Android PDF viewer)
      │    │              └── Share PDF (native OS Share Sheet)
      │
      ├── Tab: Admin (ADMIN ONLY)
      │    ├── Team / Inspector Management
      │    │    ├── + Add Member ──▶ One-Time Credentials Sheet (Copy)
      │    │    └── Tap Member ──▶ Edit Member (Reset Password / Activate / Deactivate)
      │    ├── Company Settings (Logo Upload/Remove, Contact Info, Default Disclaimer)
      │    └── Comment Library Manager (Create / Edit / Delete shared snippets)
      │
      └── Tab: Profile (Admin & Inspector)
           ├── Edit Own Profile (Name, Phone, License #; Email/Role read-only)
           ├── Change Password
           └── Logout ──▶ Login Screen
```

---

## 2. Feature Verification Checklist

| Feature | Navigation Path | Roles | Happy Path to Verify | Negative / Edge Case to Verify |
| :---: | :--- | :---: | :--- | :--- |
| **F1: Auth** | `Login` → `Tabs` | Both | Admin sees 3 tabs (`Inspections`, `Admin`, `Profile`); Inspector sees 2 tabs (`Inspections`, `Profile`). | New inspector with `must_change_password=true` is trapped on Force Change Password; deactivated user is kicked to Login on next call. |
| **F2: Team & Profile** | `Admin` → `Team` → `+ Add` / `Edit` | Admin | Create inspector (auto-gen temp password + copy), edit, reset password, deactivate/reactivate. | Admin cannot deactivate/demote self; Inspector edits own name/phone/license in `Profile` but cannot access `/v1/users` admin routes. |
| **F3: Company** | `Admin` → `Company Settings` | Admin | Upload/replace/remove logo, update contact info & disclaimer, reload persists. | Non-image or >5 MB logo rejected inline; Inspector gets `403` on writes. |
| **F4: Dashboard** | `Inspections` → `+ New` / `Card` | Both | Create inspection → opens Overview; search, status chips, cursor scroll, pull-to-refresh work. | Inspector cannot see/open another inspector's report (`403`) and can only delete own `DRAFT`; Admin filters by inactive inspector & deletes any. |
| **F5: Checklist** | `Overview` → `Section 1..10` | Both | All 10 sections snapshotted; tap statuses & descriptors; progress updates; first edit moves `DRAFT` → `IN_PROGRESS`; add/delete custom item. | `NOT_INSPECTED` blocks save without reason; standard items cannot be deleted. |
| **F6: Defects & Library** | `Section` → `Defect Editor` → `Library Picker` | Both | Insert snippet (defaults to current section + All Sections toggle), save defect → item auto-sets `DEFICIENT`. | Prompt `Replace` vs `Append` when text exists; Admin CRUDs snippets in `Admin` → `Comment Library`; Inspector cannot write snippets. |
| **F7: Photos** | `Details` / `Defect` / `Item` → `Annotation` | Both | Capture/pick photo, draw arrow/circle/box + crop + caption, upload flattened ≤1600px JPEG, edit caption in Lightbox, delete. | Caps enforced (Cover 1, Defect 6, Item 4); failed upload retries without losing annotations or duplicating (`Idempotency-Key`). Backend: `PhotoIntegrationTest` (MinIO + caps). |
| **F8: PDF & Share** | `Overview` → `Review & PDF` | Both | Generate PDF (async polling), marks `COMPLETED` when toggle ON, View PDF & Share via native OS Share Sheet. | Unchecked items show non-blocking warning; editing report flips `"Outdated — Regenerate"` banner; leaving & returning resumes active job polling. Backend: `EndToEndPdfPipelineIntegrationTest` (`%PDF-` + `is_outdated`). |
| **F9: Resilience** | All Forms & Screens | Both | Inline field errors map from API `error.param`; dirty form back-press prompts confirmation. | Network loss shows Retry banner without data loss; session expiry refreshes silently or routes cleanly to Login. |

---

## 3. Backend smoke (until mobile ships)

Run from `backend/` (Docker required for Postgres + MinIO Testcontainers; [CI](../.github/workflows/ci.yml) also installs Typst **0.13.1** for PDF tests):

```bash
./mvnw verify
```

| Area | What CI / tests cover | Maps to feature rows |
| :--- | :--- | :--- |
| API contract | `X-Request-Id`, list envelope, `expand_invalid`, idempotency replay/mismatch, `{ deleted: true }`, error envelope | F9 (+ list/pagination patterns in F4) |
| Role isolation | Inspector B blocked on Inspector A’s inspection; inspector blocked on `/v1/users`, company writes, snippet writes; admin self-demotion guardrail | F2, F3, F4, F6 |
| Auth | Deactivated JWT, `must_change_password`, login/refresh (existing `AuthIntegrationTest`, `UserManagementIntegrationTest`) | F1, F2 |
| Photos & PDF | Upload caps, presigned URLs, async `pdf_jobs`, staleness after edits | F7, F8 |

Spot checks without the app: use the seeded admin (`APP_SEED_ADMIN_*`), onboard an inspector via `POST /v1/users`, then walk the same flows as the table (create inspection → sections → defects → photos → `POST …/pdf_jobs` → `GET …/pdf`). See [docs/RELEASE.md](./RELEASE.md) for deploy env vars.

**Local dev web UIs** (`docker compose up -d`, API via `./mvnw spring-boot:run` in `backend/`):

| Tool | URL | Login |
| :--- | :--- | :--- |
| Swagger (OpenAPI) | http://localhost:8080/swagger-ui/index.html | Use `POST /v1/auth/login` in UI, then **Authorize** with Bearer JWT |
| MinIO (files) | http://localhost:9001 | `minioadmin` / `minioadmin`, bucket `home-inspection-media` |
| Adminer (Postgres) | http://localhost:8081 | System **PostgreSQL**, server **`postgres`**, user `postgres` / `postgres`, database `home_inspection` |
