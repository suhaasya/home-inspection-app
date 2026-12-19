# FE-09: Mobile UX/Error Polish, CI Checks & Fastlane iOS/Android Release Pipelines

- **Track:** Frontend / Mobile (NitroUI + TypeScript + Fastlane)
- **Feature Spec:** [feature-9-testing-polish-and-release.md](../../features/feature-9-testing-polish-and-release.md) | [API-DESIGN.md](../../API-DESIGN.md)
- **Dependencies:** `FE-08`
- **Status:** `TODO`

## Goal
Harden mobile UX and Stripe error handling across all screens, wire mobile checks into GitHub Actions CI, and configure automated Fastlane pipelines for iOS (TestFlight) and Android (Google Play Internal) releases.

## Scope & Implementation Tasks
- [ ] **Cross-App UX & Stripe Error Polish:**
  - Verify every form maps Stripe `error.param` and `error.message` directly onto field-level inline errors (and logs `error.request_id` / `X-Request-Id` for support).
  - Add global network/offline error banner + one-tap Retry for failed requests.
  - Add unsaved-changes confirmation dialog when backing out of dirty forms (Inspection Details, Defect Editor, Company Settings).
  - Ensure consistent skeleton loaders, empty states, and clean session-expiry/deactivation redirect to Login.
- [ ] **Mobile Unit Tests & CI Job (`.github/workflows/ci.yml`):**
  - Unit test `StripeApiError` parsing, `expand[]` & cursor query builders, `Idempotency-Key` retry persistence, `401` deduplicated refresh queue, Unix epoch formatters, and comment snippet Replace/Append logic.
  - Add mobile CI job running `bun install --frozen-lockfile`, `bun run typecheck`, `bun run lint`, and `bun test`.
- [ ] **Fastlane Release Pipelines (`mobile/fastlane/` & `.github/workflows/release-mobile.yml`):**
  - `ios beta`: CocoaPods → `match` → signed IPA → **TestFlight** upload via App Store Connect API Key.
  - `android internal`: Gradle `bundleRelease` (signed AAB) → `supply` upload to **Google Play Internal Testing**.
  - Trigger on version tags (`v*.*.*`) and manual `workflow_dispatch`, with staging/production `API_BASE_URL` injection documented in `docs/RELEASE.md`.

## Acceptance Criteria
- [ ] `bun run typecheck`, `bun run lint`, and `bun test` pass with zero errors in GitHub Actions CI.
- [ ] All forms map Stripe `error.param` inline, guard dirty back-navigation, and recover cleanly from network errors & account deactivation.
- [ ] Fastlane lanes and `.github/workflows/release-mobile.yml` are ready for iOS TestFlight and Android Play Internal releases.
