# BE-00: Backend Scaffolding, Docker Infra & Stripe API Foundation

- **Track:** Backend (Java 21 + Spring Boot 3 + Maven)
- **Feature Spec:** [feature-0-scaffolding.md](../../features/feature-0-scaffolding.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** None
- **Status:** `DONE`

## Goal
Scaffold the Spring Boot 3 Maven backend with package-by-feature structure, local Docker Compose infrastructure (PostgreSQL 16 + MinIO), Flyway validation, S3/MinIO storage foundation, and the shared **Strict Stripe API** infrastructure (prefixed ULIDs, `snake_case`, Unix epoch timestamps, `X-Request-Id`, Stripe `{ error }`, cursor `list` envelope, `expand[]` parser, and `Idempotency-Key` filter).

## Scope & Implementation Tasks
- [ ] **Local Infrastructure (`docker-compose.yml` & `.env.example`):**
  - Configure `postgres:16-alpine` (`5432`, DB `home_inspection`), `minio/minio:latest` (`9000`/`9001`), and `minio-init` creating private bucket `home-inspection-media`.
- [ ] **Maven Project Setup (`backend/`):**
  - Generate Spring Boot 3.4+ Maven project (`mvnw` committed, Java 21) with packages: `common`, `auth`, `users`, `company`, `inspections`, `defects`, `media`, `pdf`.
  - Add dependencies: `web`, `security`, `data-jpa`, `validation`, `actuator`, `flyway-core`, `flyway-database-postgresql`, `postgresql`, AWS SDK v2 (`s3`), `ulid-creator`, and Testcontainers.
  - Configure Jackson globally: `PropertyNamingStrategies.SNAKE_CASE`, custom `Instant` serializer/deserializer outputting **UTC Unix epoch integer seconds** (`long`), `spring.jpa.hibernate.ddl-auto=validate`.
- [ ] **Stripe API Foundation (`common/`):**
  - `PrefixedIdGenerator`: generates time-sortable prefixed ULIDs (`usr_`, `rtk_`, `cmp_`, `ins_`, `sec_`, `itm_`, `def_`, `snp_`, `pho_`, `pdf_`, `req_`).
  - `RequestIdFilter`: generates `req_...`, stores in MDC/request attribute, attaches `X-Request-Id` header on every response.
  - Global `@RestControllerAdvice` returning Stripe `{ "error": { "type", "code", "message", "param", "request_id" } }` across `400/401/403/404/409/500`.
  - `StripeListResponse<T>` (`object: "list"`, `url`, `has_more`, `data`) + cursor pagination helper (`limit` default 20/max 100, `starting_after`, `ending_before`) + `DeletedResponse` (`id`, `object`, `deleted: true`).
  - `ExpandParser`: parses repeated `?expand[]=` params and validates allowed expand paths per endpoint (throwing `400 invalid_request_error`, `code: "expand_invalid"` on unknown paths).
  - **Idempotency Middleware (`V0__create_idempotency_keys.sql` + `IdempotencyFilter`):** intercepts `POST` requests with `Idempotency-Key`, hashes request body, locks in-flight (`409 lock_timeout`), stores response for 24h, replays identical requests with `Idempotent-Replayed: true`, and rejects mismatched payloads (`400 idempotency_key_reused`).
- [ ] **S3/MinIO Media Service Foundation (`media/`):**
  - Configure `S3Client` (`internal-endpoint`) + `S3Presigner` (`public-endpoint`) and `MediaStorageService` (`upload`, `generatePresignedGetUrl` 15m TTL, `downloadBytes`, `delete`).
- [ ] **Health Check:**
  - Public `GET /v1/health` returning `{ "object": "health", "status": "up", "service": "home-inspection-api", "created": <unix_epoch> }` + `/actuator/health`.

## Acceptance Criteria
- [ ] `docker compose up -d` starts Postgres 16 + MinIO and auto-creates private bucket `home-inspection-media`.
- [ ] `./mvnw spring-boot:run` boots cleanly, attaches `X-Request-Id: req_...` on all responses, and returns `200 OK` on `GET /v1/health`.
- [ ] Validation and error responses match Stripe `{ error: { type, code, message, param, request_id } }`.
- [ ] `Idempotency-Key` replays identical `POST` requests (`Idempotent-Replayed: true`) and rejects mismatched payloads (`400 idempotency_error`).
