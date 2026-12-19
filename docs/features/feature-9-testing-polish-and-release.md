# Feature 9: Role-Isolation Integration Tests, UX Polish & Full CI/CD Release Setup

## 1. Goal
Verify end-to-end security, Stripe API contract compliance, and role isolation with automated integration tests, polish mobile UX/error handling, and ship automated CI/CD pipelines for the Spring Boot backend (Railway + Cloudflare R2) and NitroUI mobile app (Fastlane → TestFlight & Google Play Internal).

---

## 2. Backend Integration & Security Test Suite (Testcontainers)
Run via `./mvnw verify` against real **PostgreSQL 16** and **MinIO** containers:
- **Stripe API Contract Tests:**
  - Verify `X-Request-Id: req_...` on every response, prefixed ULIDs (`usr_`, `ins_`, `sec_`, `itm_`, `def_`, `snp_`, `pho_`, `pdf_`), Unix epoch integer timestamps, `{ object: "list", has_more, data }` cursor pagination (`limit`, `starting_after`, `ending_before`), `?expand[]=` resolution + `expand_invalid` rejection, `Idempotency-Key` replay (`Idempotent-Replayed: true`) & payload mismatch (`400 idempotency_error`), and `{ error: { type, code, message, param, request_id } }` on all failure cases.
- **Role-Isolation & Authorization Matrix Tests:**
  - Inspector B receives `403 permission_error` on every endpoint for Inspector A's inspection; Dashboard ignores/rejects foreign `inspector` query param.
  - Inspectors receive `403 permission_error` on `/v1/users` admin endpoints, company settings writes, and comment snippet writes.
  - Inspector soft-delete succeeds on own `DRAFT` (`200 { deleted: true }`) and fails with `403 non_draft_delete_forbidden` on `IN_PROGRESS`/`COMPLETED`.
  - Admin full access across active & deactivated inspectors' reports + self-deactivation/demotion/last-admin guardrails.
- **Auth & Revocation Tests:** Deactivating an inspector immediately rejects their active JWT (`401 account_deactivated`), revokes refresh tokens, and enforces `403 password_change_required` when `must_change_password = true`.
- **End-to-End PDF Pipeline Test:** Create inspection → verify 10 sections snapshotted → mark items → create `SAFETY_HAZARD` & `MINOR` defects → upload JPEG → `POST /v1/inspections/{id}/pdf_jobs` (`202`) → await `SUCCEEDED` → download `%PDF-` bytes from MinIO → mutate defect → assert `is_outdated == true`.

---

## 3. Mobile UX & Error-Handling Polish
- Map Stripe `error.param` and `error.message` directly to inline field errors across all forms.
- Online-first network error banner + one-tap Retry; photo upload retry without losing local annotated JPEG; unsaved-changes confirmation dialog on dirty forms.
- Consistent skeleton loaders, empty states, and clean session-expiry/deactivation redirect to Login.

---

## 4. Production Packaging & Automated CI/CD
- **`backend/Dockerfile`:** Multi-stage Temurin JDK 21 → JRE 21 Alpine with pinned **Typst** Rust binary installed (`typst --version` verified), non-root `appuser`, `-XX:MaxRAMPercentage=75.0`, `HEALTHCHECK` on `/actuator/health`.
- **GitHub Actions CI (`.github/workflows/ci.yml`):** Backend (installs pinned `typst` binary + `./mvnw verify`) + Mobile (`bun run typecheck`, `bun run lint`, `bun test`).
- **Automated Backend CD (`.github/workflows/deploy-backend.yml`):** Auto-deploys `main` to **Railway** (Spring Boot Docker + managed Postgres 16) connected to private **Cloudflare R2** bucket, verifying `/v1/health`.
- **Mobile Fastlane Release Pipeline (`mobile/fastlane/` + `.github/workflows/release-mobile.yml`):** Triggered on `v*.*.*` tags or manual dispatch — iOS (`macOS` runner → `match` → **TestFlight**) and Android (`ubuntu` runner → signed AAB → **Google Play Internal**), documented in `docs/RELEASE.md`.

---

## 5. Acceptance Criteria
- [ ] All Stripe contract, role-isolation, auth/deactivation, soft-delete, and E2E PDF Testcontainers tests pass in CI (`./mvnw verify`).
- [ ] Mobile typecheck, lint, and unit tests pass in CI; forms handle Stripe `error.param`, network retries, and forced logouts cleanly.
- [ ] Pushing to `main` deploys backend to Railway + Postgres + Cloudflare R2; tagging `v1.0.0` runs Fastlane iOS/Android release pipelines.
