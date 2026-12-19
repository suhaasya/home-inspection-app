# FE-00: NitroUI Mobile Scaffolding, Design Tokens & Stripe-Parity API Client

- **Track:** Frontend / Mobile (NitroUI + Bun + React + TypeScript)
- **Feature Spec:** [feature-0-scaffolding.md](../../features/feature-0-scaffolding.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `BE-00`
- **Status:** `TODO`

## Goal
Scaffold the cross-platform NitroUI mobile app (iOS & Android) with Bun and TypeScript, establish the feature-folder structure, shared design tokens, a typed **Stripe-parity API client** (`snake_case`, cursor pagination, `expand[]`, `Idempotency-Key`, Unix epoch helpers, Stripe `{ error }` parsing), and a health-check screen.

## Scope & Implementation Tasks
- [ ] **NitroUI Project Scaffolding (`mobile/`):**
  - Initialize with `bunx create-nitro-ui@latest` (committing `ios/` and `android/`).
  - Configure strict TypeScript, ESLint/formatter, and `bun run typecheck`, `bun run lint`, `bun test`.
  - Create directory structure: `src/api/`, `src/config/`, `src/navigation/`, `src/theme/`, `src/components/`, `src/features/{auth,dashboard,inspections,defects,photos,pdf,admin}/`.
- [ ] **Environment & Platform Config (`src/config/`):**
  - Configure `API_BASE_URL` (`http://localhost:8080` iOS Simulator, `http://10.0.2.2:8080` Android Emulator) + staging/prod overrides.
- [ ] **Stripe-Parity Typed API Client (`src/api/client.ts`):**
  - Base path `/v1/...`, `snake_case` TypeScript interfaces matching [API-DESIGN.md](../../API-DESIGN.md), and `StripeList<T>` (`object: "list"`, `url`, `has_more`, `data`), `DeletedResource` (`id`, `object`, `deleted: true`).
  - Query builder supporting `limit`, `starting_after`, `ending_before`, and repeated `expand[]` params (`?expand[]=inspector&expand[]=data.photos`).
  - Automatic `Idempotency-Key` generation helper for `POST` mutations (reusing the same key across retries of a single user action).
  - Parse Stripe `{ error: { type, code, message, param, request_id } }` into a typed `StripeApiError` class and capture `X-Request-Id` for diagnostics.
  - Utility helpers for formatting UTC Unix epoch integer timestamps (`number`) into localized dates/times.
  - Hook points for Bearer token injection and `401` refresh interception (wired in `FE-01`).
- [ ] **Design System Primitives (`src/theme/` & `src/components/`):**
  - Color tokens (including severity colors: Red `#DC2626`, Orange `#EA580C`, Amber `#CA8A04`, Blue `#2563EB`), typography, spacing, safe-area helpers, and base components (`ScreenContainer`, `Button`, `TextField`, `Badge`, `Card`, `EmptyState`, `LoadingSpinner`).
- [ ] **Health Check Boot Screen:**
  - Call `GET /v1/health` on launch and render a connected/disconnected status screen.

## Acceptance Criteria
- [ ] `mobile/` boots via `bun run start` on iOS Simulator and Android Emulator and connects to `GET /v1/health`.
- [ ] `bun run typecheck` and `bun run lint` pass with zero errors.
- [ ] `StripeApiError`, `expand[]` query builder, cursor helpers, and `Idempotency-Key` attachment work cleanly.
