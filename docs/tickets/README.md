# Home Inspection App — Engineering Tickets (Features 0–9)

Separate **Backend** (`Spring Boot 3 / Java 21 / Maven`) and **Frontend** (`NitroUI / Bun / React + TypeScript`) implementation tickets derived from the finalized specifications in [docs/features/](../features/) and standardized on **Strict Stripe API Parity** ([docs/API-DESIGN.md](../API-DESIGN.md)).

## Ticket Board

| Feature | Feature Spec | Backend Ticket | Frontend Ticket |
| :---: | :--- | :--- | :--- |
| **0** | [Scaffolding & Conventions](../features/feature-0-scaffolding.md) | [BE-00: Backend Scaffolding & Local Infra](./backend/BE-00-scaffolding-and-infra.md) | [FE-00: NitroUI Scaffolding & API Client](./frontend/FE-00-nitroui-scaffolding-and-api-client.md) |
| **1** | [Auth, Roles & Navigation](../features/feature-1-auth-and-navigation.md) | [BE-01: JWT Auth, Roles & Seeded Admin](./backend/BE-01-auth-roles-and-seeded-admin.md) | [FE-01: Auth Flows & Role-Based Navigation](./frontend/FE-01-auth-flows-and-role-navigation.md) |
| **2** | [Admin User Management](../features/feature-2-user-management.md) | [BE-02: Admin User Onboarding & Deactivation](./backend/BE-02-admin-user-management.md) | [FE-02: Team Management & Profile Screens](./frontend/FE-02-team-management-and-profile.md) |
| **3** | [Company Settings & Logo](../features/feature-3-company-settings.md) | [BE-03: Company Settings & S3 Logo Upload](./backend/BE-03-company-settings-and-logo.md) | [FE-03: Company Settings & Logo Upload UI](./frontend/FE-03-company-settings-and-logo-upload.md) |
| **4** | [Inspection Jobs & Dashboard](../features/feature-4-inspection-jobs.md) | [BE-04: Inspection CRUD, Dashboard & Soft-Delete](./backend/BE-04-inspection-jobs-and-dashboard.md) | [FE-04: Dashboard & Inspection Job Forms](./frontend/FE-04-dashboard-and-inspection-job-forms.md) |
| **5** | [10-Section Checklist](../features/feature-5-checklist.md) | [BE-05: Checklist Snapshotting & Progress](./backend/BE-05-checklist-snapshotting-and-progress.md) | [FE-05: Overview & Section Checklist UI](./frontend/FE-05-inspection-overview-and-section-checklist.md) |
| **6** | [Defects & Comment Library](../features/feature-6-defects-and-library.md) | [BE-06: Defects & Comment Library API](./backend/BE-06-defects-and-comment-library.md) | [FE-06: Defect Editor & Library Picker UI](./frontend/FE-06-defect-editor-and-comment-library.md) |
| **7** | [Photos & Annotation](../features/feature-7-photos-and-annotation.md) | [BE-07: Photo Uploads & Presigned Media](./backend/BE-07-photo-uploads-and-presigned-media.md) | [FE-07: Camera, Annotation Canvas & Compression](./frontend/FE-07-photo-capture-annotation-and-upload.md) |
| **8** | [Async PDF & Share Sheet](../features/feature-8-pdf-generation.md) | [BE-08: Async Typst PDF Job Queue](./backend/BE-08-async-pdf-generation.md) | [FE-08: Report Preview, Polling & OS Share](./frontend/FE-08-report-preview-and-pdf-share.md) |
| **9** | [Tests, Polish & CI/CD](../features/feature-9-testing-polish-and-release.md) | [BE-09: Integration Tests & Railway/R2 CI/CD](./backend/BE-09-integration-tests-and-backend-cicd.md) | [FE-09: UX Polish & Fastlane CI/CD](./frontend/FE-09-ux-polish-and-fastlane-cicd.md) |

### Cross-cutting backend

| Ticket | Description |
| :--- | :--- |
| [BE-10: OpenAPI 3 & Swagger UI](./backend/BE-10-openapi-swagger-ui.md) | Auto-generated API docs + interactive Swagger UI (`APP_OPENAPI_ENABLED`) |

## Dependency Order
- **Parallelizable Track Starts:** `BE-00` and `FE-00` can start together; from Feature 1 onward, each `FE-0N` depends on `FE-0(N-1)` and its matching `BE-0N` API contract.
- **Suggested Vertical Slicing:** Deliver `BE-0N` → `FE-0N` per milestone so every feature is testable end-to-end before moving to the next.
