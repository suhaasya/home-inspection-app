# Release & Deployment

## Local development (`docker compose`)

| Service | URL | Notes |
|---------|-----|--------|
| PostgreSQL | `localhost:5433` | DB `home_inspection`, user/password `postgres` / `postgres` |
| **Adminer** | http://localhost:8081 | Web SQL UI; server name **`postgres`** (Docker service hostname) |
| MinIO console | http://localhost:9001 | `minioadmin` / `minioadmin` |
| API + Swagger | http://localhost:8080 | Swagger UI when `APP_OPENAPI_ENABLED=true` (default locally) |

Adminer is for **local compose only** — do not expose it on production networks.

## Backend (Railway + PostgreSQL + Cloudflare R2)

### Railway service

1. Create a Railway project with **PostgreSQL 16** (managed plugin).
2. Add a service from this repo with **root directory** `backend` and build using [`backend/Dockerfile`](../backend/Dockerfile).
3. Attach the Postgres plugin and map `DATABASE_URL` (JDBC form) into the service:
   - `DATABASE_URL` — `jdbc:postgresql://…` (Railway may supply `postgresql://`; convert if needed)
   - `DATABASE_USERNAME` / `DATABASE_PASSWORD` — if not embedded in the URL

### Cloudflare R2 (S3-compatible media)

Configure the Spring `app.storage.*` settings on Railway:

| Variable | Notes |
|----------|--------|
| `STORAGE_INTERNAL_ENDPOINT` | R2 S3 API endpoint (e.g. `https://<account_id>.r2.cloudflarestorage.com`) |
| `STORAGE_PUBLIC_ENDPOINT` | Same endpoint or public edge URL used in presigned URLs |
| `STORAGE_ACCESS_KEY` | R2 access key id |
| `STORAGE_SECRET_KEY` | R2 secret access key |
| `STORAGE_BUCKET` | R2 bucket name |
| `STORAGE_REGION` | `auto` (R2 convention) |
| `STORAGE_PATH_STYLE_ACCESS` | `false` for R2 |
| `STORAGE_AUTO_CREATE_BUCKET` | `false` in production (create bucket in Cloudflare) |

### Auth & app secrets

| Variable | Notes |
|----------|--------|
| `APP_JWT_SECRET` | At least 32 bytes; rotate on compromise |
| `APP_OPENAPI_ENABLED` | Set to `false` in production (Swagger UI + `/v3/api-docs`; default `true` locally) |
| `APP_SEED_ADMIN_EMAIL` / `APP_SEED_ADMIN_PASSWORD` | Bootstrap admin (first deploy only; change password after login) |

### Typst

The production image ships **Typst 0.13.1** (`typst --version` in Dockerfile). Override binary path with `APP_TYPST_BINARY` if needed.

### GitHub Actions CD

- **CI:** [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) runs `./mvnw verify` (with Typst) and mobile `bun` checks on every PR and `main` push.
- **CD:** [`.github/workflows/deploy-backend.yml`](../.github/workflows/deploy-backend.yml) deploys `main` to Railway when `backend/**` changes.

**Repository secrets**

| Secret | Purpose |
|--------|---------|
| `RAILWAY_TOKEN` | Railway project deploy token |
| `BACKEND_PUBLIC_URL` | Public HTTPS base URL for post-deploy `/v1/health` check (optional) |

## Mobile (future)

Fastlane release pipelines for TestFlight and Google Play Internal are described in [FE-09](tickets/frontend/FE-09-ux-polish-and-fastlane-cicd.md) and are not automated in this ticket.