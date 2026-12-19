# BE-09: Stripe Contract & Role-Isolation Tests, Dockerfile & Railway/R2 CI/CD

- **Track:** Backend (Java 21 + Spring Boot 3)
- **Feature Spec:** [feature-9-testing-polish-and-release.md](../../features/feature-9-testing-polish-and-release.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-08`
- **Status:** `TODO`

## Goal
Deliver a comprehensive Testcontainers integration test suite verifying Stripe API parity, role isolation, and end-to-end PDF generation, plus a production multi-stage Dockerfile and automated GitHub Actions CI/CD deploying to Railway (Postgres) + Cloudflare R2.

## Scope & Implementation Tasks
- [ ] **Testcontainers Integration Test Suite (`backend/src/test/...`):**
  - Shared `AbstractIntegrationTest` spinning up PostgreSQL 16 + MinIO containers.
  - **Stripe API Contract Tests:** Verify `X-Request-Id: req_...` on all responses, prefixed ULIDs, Unix epoch integer timestamps, `{ object: "list", has_more, data }` cursor pagination, `?expand[]=` + `400 expand_invalid`, `Idempotency-Key` replay (`Idempotent-Replayed: true`) + mismatch (`400 idempotency_key_reused`), `{ deleted: true }` on `DELETE`, and `{ error: { type, code, message, param, request_id } }`.
  - **Role-Isolation & Auth Tests:** Inspector B blocked (`403 permission_error`) on all Inspector A endpoints; Inspector blocked on Admin `/v1/users`, company settings writes, comment snippet writes, and non-`DRAFT` soft-delete (`403 non_draft_delete_forbidden`); deactivated inspector active JWT rejected immediately (`401 account_deactivated`); `must_change_password` lock (`403 password_change_required`); Admin self-protection guardrails.
  - **End-to-End PDF Pipeline Test:** Create inspection → verify 10 sections snapshotted → mark items → create `SAFETY_HAZARD` & `MINOR` defects → upload JPEG → `POST /v1/inspections/{id}/pdf_jobs` (`202`) → poll until `SUCCEEDED` → download `%PDF-` bytes from MinIO → mutate defect → assert `is_outdated == true`.
- [ ] **Production Dockerfile (`backend/Dockerfile`):**
  - Multi-stage Temurin JDK 21 → JRE 21 Alpine; install pinned **Typst** Rust static binary (musl) and verify `typst --version`; non-root `appuser`, `-XX:MaxRAMPercentage=75.0`, `HEALTHCHECK` on `/actuator/health`.
- [ ] **GitHub Actions CI & Automated CD:**
  - `.github/workflows/ci.yml` (backend job): installs pinned `typst` binary and runs `./mvnw verify` on every PR and push to `main`.
  - `.github/workflows/deploy-backend.yml`: auto-deploys `main` to **Railway** via `RAILWAY_TOKEN` and verifies `/v1/health`; document Railway Postgres + Cloudflare R2 secrets in `docs/RELEASE.md`.

## Acceptance Criteria
- [ ] `./mvnw verify` passes all unit, Stripe contract, role-isolation, and E2E PDF Testcontainers tests in CI.
- [ ] `backend/Dockerfile` builds a clean non-root production image passing `/actuator/health`.
- [ ] Pushing to `main` deploys automatically to Railway connected to managed Postgres 16 and private Cloudflare R2.
