# Feature Map for Testing & User Navigation

Single reference for how `ADMIN` and `INSPECTOR` users navigate the mobile app and what to verify per feature.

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
| **F7: Photos** | `Details` / `Defect` / `Item` → `Annotation` | Both | Capture/pick photo, draw arrow/circle/box + crop + caption, upload flattened ≤1600px JPEG, edit caption in Lightbox, delete. | Caps enforced (Cover 1, Defect 6, Item 4); failed upload retries without losing annotations or duplicating (`Idempotency-Key`). |
| **F8: PDF & Share** | `Overview` → `Review & PDF` | Both | Generate PDF (async polling), marks `COMPLETED` when toggle ON, View PDF & Share via native OS Share Sheet. | Unchecked items show non-blocking warning; editing report flips `"Outdated — Regenerate"` banner; leaving & returning resumes active job polling. |
| **F9: Resilience** | All Forms & Screens | Both | Inline field errors map from Stripe `error.param`; dirty form back-press prompts confirmation. | Network loss shows Retry banner without data loss; session expiry refreshes silently or routes cleanly to Login. |
