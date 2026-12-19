# Home Inspection App — MVP Specification (v1)

## 1. Product Overview
A cross-platform mobile application (iOS & Android) that enables home inspectors to conduct standardized residential property inspections on-site and generate clean, branded, photo-backed **PDF reports** for customers—without requiring customers to install an app or create an account.

### Target Users & Roles
The app supports **two authenticated roles** inside the **same cross-platform app**, plus **read-only PDF recipients**:

| Role | App Access | Core Responsibilities |
| :--- | :--- | :--- |
| **Admin** | Full access (same app) | Everything an Inspector can do, plus onboarding/managing inspectors, configuring company branding/templates, and viewing/editing/deleting reports across **all** inspectors. |
| **Inspector** | Scoped access (same app) | Create, view, edit, and generate PDFs for **their own** inspection reports only. |
| **Customer** | None (no login, no app) | Receives the finalized inspection report as a **PDF** (shared via email, WhatsApp, Files, etc.). |

---

## 2. Role & Permissions Matrix

| Capability | Admin | Inspector |
| :--- | :---: | :---: |
| Login / Logout / Change Password | Yes | Yes |
| Onboard / Activate / Deactivate Inspectors | Yes | No |
| Edit Company Branding & Default Legal Disclaimer | Yes | No |
| Manage Shared Comment Library | Yes | View / Insert Only |
| Create Inspection Report | Yes | Yes |
| View / Edit Own Reports | Yes | Yes |
| View / Edit Other Inspectors' Reports | Yes | No |
| Delete Reports (Soft Delete) | Yes *(any report)* | Own `DRAFT` reports only |
| Upload / Annotate / Delete Photos | Yes *(any report)* | Yes *(own reports)* |
| Generate & Share PDF Report | Yes *(any report)* | Yes *(own reports)* |

> **Data Safety Rule:** Users and reports use **deactivation / soft-delete** (`is_active = false` / `deleted_at`) so deactivating an inspector never destroys or orphans historical reports.

---

## 3. Tech Stack & Architecture (v1)

- **Mobile App (iOS & Android):** [NitroUI](https://nitro-ui.com/) (React + TypeScript) — single cross-platform app with role-based navigation for `ADMIN` and `INSPECTOR`.
- **Backend API:** Java 21 + **Spring Boot 3** (REST API, Spring Security with JWT, Spring Data JPA, Flyway migrations).
- **Database:** **PostgreSQL 16**.
- **Media Storage:** S3-compatible object storage (AWS S3 / Cloudflare R2 / MinIO locally) for compressed photos and generated PDFs.
- **PDF Generation:** **Server-side in Spring Boot via [Typst](https://typst.app/)** (Rust-based typesetting binary invoked on data JSON + `.typ` template) for fast, deterministic, publication-grade layouts across iOS and Android.
- **Connectivity (v1):** **Online-first** (offline-first sync deferred to v2).

---

## 4. MVP Scope (What's In v1)

### 4.1 Authentication & Admin Inspector Onboarding
- Email + password login with JWT access/refresh tokens (`ADMIN` / `INSPECTOR`).
- Admin creates inspector accounts (name, email, phone, license #, temporary password) and can activate/deactivate them at any time.
- Deactivated inspectors are immediately blocked from API access while their past reports remain visible to Admin.

### 4.2 Company Settings (Admin Only)
- Company name, logo upload, contact email/phone, website, and default legal disclaimer/scope text automatically applied to every generated PDF.

### 4.3 Inspection Job Management & Dashboard
- **Role-Scoped Dashboard:**
  - Inspectors see only their own reports.
  - Admins see all reports across all inspectors, filterable by **Inspector**, **Status** (`DRAFT`, `IN_PROGRESS`, `COMPLETED`), and **Search** (address or client name).
- **Job Metadata:** Property address, cover photo, property type, year built, approx. sq ft, inspection date, weather/temperature, utilities status (water/gas/electric), client contact info, and optional real estate agent contact info.

### 4.4 Standard 10-Section Residential Checklist
Each new inspection snapshots the standard residential checklist so future updates never alter past reports:
1. Roof & Attic
2. Exterior & Grounds
3. Structure & Foundation
4. Electrical
5. Heating & Cooling (HVAC)
6. Plumbing
7. Interior (Walls, Ceilings, Floors, Doors, Windows)
8. Insulation & Ventilation
9. Kitchen & Appliances
10. Garage / Outbuildings

- **Item Statuses:** `INSPECTED`, `DEFICIENT`, `NOT_INSPECTED` (with reason), `NOT_PRESENT`.
- **System Descriptors:** Quick multi-select tags per section (e.g., roofing material, electrical panel amps, water heater type).
- **Progress Tracking:** Completion count per section (e.g., `6/8 items checked`).

### 4.5 Defect Logging & Reusable Comment Library
- **Severity Levels:**
  - `SAFETY_HAZARD` (Red) — Immediate safety risk
  - `MAJOR` (Orange) — Significant defect or system failure
  - `MINOR` (Yellow) — Routine maintenance / minor repair
  - `MONITOR` (Blue) — Aging component / informational
- **Defect Fields:** Title, location, severity, description, recommended action, attached photos.
- **Reusable Comment Library:** Pre-seeded searchable library of common defect descriptions & recommendations (one-tap insert); Admin can add/edit/delete shared snippets.

### 4.6 Photo Capture & On-Device Annotation
- In-app camera capture + photo gallery picker linked directly to a defect or cover photo.
- On-device compression before upload.
- Essential annotations: **arrows**, **circles/boxes**, **crop**, and short **caption**.

### 4.7 Server-Side PDF Report Generation & Delivery
- **PDF Sections:**
  1. **Cover Page:** Company logo, cover photo, property address, client name, inspection date, inspector name & license #.
  2. **Scope & Disclaimer:** From Company Settings.
  3. **Executive Summary:** Auto-compiled list of all `SAFETY_HAZARD` and `MAJOR` defects.
  4. **Section-by-Section Details:** System descriptors, item statuses, defect narratives, recommendations, and annotated photos.
- **Delivery:** Download PDF and share via native OS Share Sheet (WhatsApp, Email, Files, AirDrop).

---

## 5. Out of Scope for v1 (Non-Goals)
- Offline-first local SQLite database & background sync *(planned for v2)*.
- Customer / Realtor login portals or web report viewer.
- Payments, invoicing, tax calculation, or accounting integrations.
- Online booking calendars, dispatch scheduling, or CRM/marketing automation.
- E-signature pre-inspection agreements.
- Repair cost estimators or contractor marketplaces.
- AI photo defect detection *(AI note polishing considered for v2)*.
- Specialized hardware SDKs (thermal cameras, 360° cameras, LiDAR).

---

## 6. Mobile App Screen Map (Single NitroUI App)

**Shared Screens (Admin & Inspector):**
1. Login
2. Inspections Dashboard *(Admin gets Inspector filter)*
3. Create / Edit Inspection Details
4. Inspection Overview *(10 sections + progress + Review/PDF button)*
5. Section Detail *(descriptors + checklist items)*
6. Defect Editor *(severity, comment library picker, photos)*
7. Photo Annotation *(arrows, circles/boxes, crop, caption)*
8. Report Preview & PDF Share
9. Profile & Change Password

**Admin-Only Screens:**
10. Team / Inspector Management *(list, onboard, activate/deactivate)*
11. Company Settings *(logo, contact info, default disclaimer)*
12. Comment Library Manager

---

## 7. Core Data Model
- `users` (`id`, `name`, `email`, `password_hash`, `phone`, `license_number`, `role`, `is_active`, `created_at`)
- `company_settings` (`id`, `company_name`, `logo_url`, `phone`, `email`, `website`, `default_disclaimer`)
- `comment_snippets` (`id`, `section_key`, `title`, `default_severity`, `description`, `recommendation`, `created_by`)
- `inspections` (`id`, `inspector_id`, `status`, `property_address`, `property_type`, `year_built`, `sq_ft`, `cover_photo_url`, `inspection_date`, `weather`, `utilities_json`, `client_name`, `client_email`, `client_phone`, `agent_name`, `pdf_url`, `deleted_at`, `created_at`, `updated_at`)
- `inspection_sections` (`id`, `inspection_id`, `section_key`, `title`, `sort_order`, `descriptors_json`, `notes`)
- `inspection_items` (`id`, `section_id`, `title`, `sort_order`, `status`, `not_inspected_reason`)
- `defects` (`id`, `item_id`, `severity`, `title`, `location`, `description`, `recommendation`, `created_at`)
- `photos` (`id`, `inspection_id`, `defect_id`, `item_id`, `storage_key`, `image_url`, `caption`, `sort_order`, `created_at`)

---

## 8. Implementation Milestones (Feature 0 → Feature 9)
- **Feature 0:** Monorepo scaffolding (`backend/` Spring Boot, `mobile/` NitroUI, `docker-compose.yml` Postgres + MinIO) & health check.
- **Feature 1:** JWT Auth, `ADMIN`/`INSPECTOR` roles, seeded Admin, and role-based mobile navigation.
- **Feature 2:** Admin inspector onboarding, profile editing, and activate/deactivate management.
- **Feature 3:** Admin Company Settings & logo upload to S3/MinIO.
- **Feature 4:** Inspection Job CRUD, role-scoped dashboard, and soft-delete.
- **Feature 5:** Standard 10-section residential checklist snapshotting, descriptors, and item status tracking.
- **Feature 6:** Defect logging (4 severity levels) + searchable reusable Comment Library.
- **Feature 7:** Camera/gallery photo capture, on-device compression, arrow/circle annotation, and cloud storage.
- **Feature 8:** Server-side Typst PDF generation & native OS Share Sheet delivery.
- **Feature 9:** Role-isolation integration tests, UX/error polish, and v1 release setup.
