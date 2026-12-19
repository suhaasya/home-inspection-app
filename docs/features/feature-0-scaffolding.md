# Feature 0: Monorepo Scaffolding, Local Infrastructure & Stripe API Conventions

## 1. Goal
Establish a clean, runnable monorepo for the Home Inspection App with:
- A **Spring Boot 3 (Java 21, Maven)** backend structured by feature.
- A **NitroUI (Bun, React + TypeScript)** cross-platform mobile app (iOS & Android).
- A **Docker Compose** local environment (PostgreSQL 16 + MinIO S3-compatible object storage).
- **Strict 100% Stripe API design parity** across all endpoints (see [API-DESIGN.md](../API-DESIGN.md)).

---

## 2. Monorepo Structure

```text
home-inspection-app/
├── docker-compose.yml            # PostgreSQL 16 + MinIO + bucket init
├── .env.example                  # Shared local env variables template
├── docs/
│   ├── MVP.md
│   ├── API-DESIGN.md             # Canonical Stripe API conventions
│   ├── features/
│   └── tickets/
├── backend/                      # Java 21 + Spring Boot 3 + Maven
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/homeinspection/
│       │   │   ├── HomeInspectionApplication.java
│       │   │   ├── common/       # Stripe error handler, PrefixedIdGenerator (ULID),
│       │   │   │                 # RequestIdFilter, IdempotencyFilter, ExpandParser, ListResponse
│       │   │   ├── auth/         # Feature 1
│       │   │   ├── users/        # Feature 2
│       │   │   ├── company/      # Feature 3
│       │   │   ├── inspections/  # Feature 4 & 5
│       │   │   ├── defects/      # Feature 6
│       │   │   ├── media/        # Feature 7 (S3/MinIO service, presigned URLs)
│       │   │   └── pdf/          # Feature 8 (Typst Rust binary PDF renderer)
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-local.yml
│       │       ├── db/migration/ # Flyway SQL migrations (V1__..., V2__...)
│       │       └── templates/    # Checklist JSON & Typst (.typ) PDF templates (Feature 5 & 8)
│       └── test/
│           └── java/com/homeinspection/
└── mobile/                       # NitroUI (Bun + React + TypeScript)
    ├── package.json
    ├── ios/
    ├── android/
    └── src/
        ├── index.tsx             # registerApp(App)
        ├── App.tsx               # Root provider & navigation shell
        ├── api/                  # Typed Stripe-style HTTP client, Idempotency-Key & refresh interceptor
        ├── config/               # API_BASE_URL, environment config
        ├── navigation/           # Role-based router/tabs (Feature 1+)
        ├── theme/                # Shared colors, typography, spacing tokens
        ├── components/           # Reusable UI primitives
        └── features/             # Feature-scoped screens & hooks
```

---

## 3. Local Infrastructure (`docker-compose.yml`)

| Service | Image | Ports | Purpose |
| :--- | :--- | :--- | :--- |
| `postgres` | `postgres:16-alpine` | `5432:5432` | Primary relational database (`home_inspection`) |
| `minio` | `minio/minio:latest` | `9000:9000` (S3 API), `9001:9001` (Console) | Local S3-compatible object storage |
| `minio-init` | `minio/mc:latest` | — | One-shot init container creating private bucket `home-inspection-media` |

---

## 4. Backend Setup (`backend/`)
- **Runtime & Build:** Java 21, Spring Boot 3.4+, **Maven** (`mvnw` wrapper committed).
- **Package Organization:** Package-by-feature (`common`, `auth`, `users`, `company`, `inspections`, `defects`, `media`, `pdf`).
- **Core Dependencies:** `spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-actuator`, `flyway-core`, `flyway-database-postgresql`, `postgresql`, AWS SDK v2 (`software.amazon.awssdk:s3`), ULID generator (`com.github.f4b6a3:ulid-creator`), and Testcontainers.
- **Database Migrations:** Managed strictly via **Flyway** (`spring.jpa.hibernate.ddl-auto=validate`).
- **Idempotency Table (`V0__create_idempotency_keys.sql`):**
  - `idempotency_keys` (`id` VARCHAR(40), `user_id` VARCHAR(40), `idempotency_key` VARCHAR(255), `method` VARCHAR(10), `path` VARCHAR(255), `request_hash` VARCHAR(64), `status_code` INT, `response_body` TEXT, `locked_at` TIMESTAMPTZ, `created_at` TIMESTAMPTZ, `expires_at` TIMESTAMPTZ; unique `(user_id, idempotency_key)`).

---

## 5. Mobile Setup (`mobile/`)
- **Framework:** **NitroUI** scaffolded with `bunx create-nitro-ui@latest`, using **Bun**, **React**, **TypeScript**, and `nitro-ui-renderer`.
- **Native Projects:** `ios/` and `android/` committed directly in `mobile/`.
- **API Client:** Centralized fetch wrapper in `src/api/client.ts` supporting `snake_case` Stripe payloads, `StripeList<T>` cursor pagination, `expand[]` query builder, automatic `Idempotency-Key` generation on `POST` mutations, `X-Request-Id` logging, and Stripe `{ error }` parsing.

---

## 6. Cross-Cutting Conventions (Strict Stripe Parity — Applied to Features 1–9)
Full reference in [API-DESIGN.md](../API-DESIGN.md):
- **Prefixed ULIDs (`VARCHAR(40)`):** `usr_`, `rtk_`, `cmp_`, `ins_`, `sec_`, `itm_`, `def_`, `snp_`, `pho_`, `pdf_`, `req_`.
- **Base Path & Casing:** `/v1/...` with `snake_case` JSON fields and query params.
- **Object Discriminator & Deletions:** Every resource includes `"object": "<type>"`; `DELETE` returns `200 OK` `{ "id": "...", "object": "...", "deleted": true }`.
- **Timestamps:** PostgreSQL `TIMESTAMPTZ` serialized as **UTC Unix epoch integer seconds** (`created: 1764942000`).
- **Cursor Pagination:** `limit` (default `20`, max `100`), `starting_after`, `ending_before` returning `{ "object": "list", "url": "...", "has_more": boolean, "data": [...] }`.
- **Expandable Relationships:** `?expand[]=...` (e.g., `?expand[]=inspector`, `?expand[]=data.inspector`).
- **Idempotency:** `Idempotency-Key` header on all `POST` endpoints (24h TTL, payload hash validation, `Idempotent-Replayed: true`).
- **Tracing & Errors:** `X-Request-Id: req_...` on every response; Stripe `{ "error": { "type", "code", "message", "param", "request_id" } }` error envelope.

### Media Storage Pattern
- **Bucket Privacy:** Single **private** S3/MinIO bucket (`home-inspection-media`):
  - Company logo: `company/logo/{id}.{ext}`
  - Cover photo: `inspections/{inspection_id}/cover/{id}.{ext}`
  - Defect/item photos: `inspections/{inspection_id}/photos/{id}.{ext}`
  - Generated PDFs: `inspections/{inspection_id}/reports/{job_id}.pdf`
- **Uploads:** Backend-proxied `multipart/form-data` uploads with server-side MIME/size/ownership validation.
- **Reads:** Store `storage_key` in DB; return freshly signed **15-minute presigned GET URLs** (supporting separate `internal-endpoint` and `public-endpoint`).

### Health Check Endpoints
- `GET /v1/health` (public): Returns `{ "object": "health", "status": "up", "service": "home-inspection-api", "created": 1764942000 }`.
- `GET /actuator/health`: Standard Spring Boot Actuator health.

---

## 7. Acceptance Criteria
- [ ] `docker compose up -d` starts PostgreSQL 16 + MinIO and auto-creates private bucket `home-inspection-media`.
- [ ] `./mvnw spring-boot:run` starts cleanly, runs Flyway migrations, attaches `X-Request-Id: req_...` to every response, and returns `200 OK` on `GET /v1/health`.
- [ ] Global error handler returns Stripe `{ "error": { "type", "code", "message", "param", "request_id" } }` for 400/401/403/404/409/500 responses.
- [ ] `Idempotency-Key` middleware replays identical `POST` requests (`Idempotent-Replayed: true`) and rejects mismatched payloads (`400 idempotency_error`).
- [ ] `mobile/` boots in iOS Simulator and Android Emulator via `bun run start` and connects to `GET /v1/health`.
