# API Design Standard (Strict Stripe Parity)

All backend endpoints in the Home Inspection App follow **Stripe's REST API design conventions** strictly. Every feature spec and ticket (`BE-00`–`BE-09`, `FE-00`–`FE-09`) adheres to the rules in this document.

---

## 1. Base Path & Naming
- **Versioned Base Path:** `/v1/...` (e.g., `/v1/inspections`, `/v1/users`, `/v1/comment_snippets`, `/v1/company_settings`).
- **Casing:** `snake_case` everywhere — URL segments, query parameters, JSON request bodies, and JSON response fields.
- **HTTP Verbs:**
  - `GET` — retrieve a resource or list
  - `POST` — create a resource, update via action endpoint, or trigger an async job
  - `PATCH` — partial resource update
  - `PUT` — full singleton replacement (`/v1/company_settings`)
  - `DELETE` — delete/soft-delete a resource (returns Stripe deletion confirmation object)

---

## 2. Prefixed Resource IDs (Time-Sortable ULIDs)
All primary keys are generated as **prefixed ULIDs** (stored as `VARCHAR(40)` in PostgreSQL), giving instant human-readable debugging and natural chronological sorting for cursor pagination:

| Prefix | Resource | Example |
| :--- | :--- | :--- |
| `usr_` | User (`ADMIN` / `INSPECTOR`) | `usr_01JFW9X2K8M3N4P5Q6R7S8T9V0` |
| `rtk_` | Refresh Token | `rtk_01JFW9X2K8M3N4P5Q6R7S8T9V1` |
| `cmp_` | Company Settings (singleton) | `cmp_01JFW9X2K8M3N4P5Q6R7S8T9V2` |
| `ins_` | Inspection | `ins_01JFW9X2K8M3N4P5Q6R7S8T9V3` |
| `sec_` | Inspection Section | `sec_01JFW9X2K8M3N4P5Q6R7S8T9V4` |
| `itm_` | Inspection Item | `itm_01JFW9X2K8M3N4P5Q6R7S8T9V5` |
| `def_` | Defect | `def_01JFW9X2K8M3N4P5Q6R7S8T9V6` |
| `snp_` | Comment Snippet | `snp_01JFW9X2K8M3N4P5Q6R7S8T9V7` |
| `pho_` | Photo | `pho_01JFW9X2K8M3N4P5Q6R7S8T9V8` |
| `pdf_` | PDF Generation Job | `pdf_01JFW9X2K8M3N4P5Q6R7S8T9V9` |
| `req_` | Request Trace ID (`X-Request-Id`) | `req_01JFW9X2K8M3N4P5Q6R7S8T9VA` |

---

## 3. Object Discriminator & Deletion Responses
Every JSON response object includes an `"object"` string identifying its type (`"user"`, `"inspection"`, `"inspection_section"`, `"inspection_item"`, `"defect"`, `"comment_snippet"`, `"photo"`, `"pdf_job"`, `"company_settings"`, `"auth_session"`, `"list"`).

Successful `DELETE` endpoints return `200 OK` with a Stripe-style deletion confirmation:
```json
{
  "id": "ins_01JFW9X2K8M3N4P5Q6R7S8T9V3",
  "object": "inspection",
  "deleted": true
}
```

---

## 4. Unix Epoch Integer Timestamps
- All timestamps are stored as `TIMESTAMPTZ` in PostgreSQL and serialized in JSON as **UTC Unix epoch integer seconds** (`long`), e.g.:
  - `created`: `1764942000`
  - `updated`: `1764942300`
  - `pdf_generated_at`: `1764942500` (or `null`)
- Calendar-only dates without timezones (e.g., `inspection_date`) use `"YYYY-MM-DD"` strings.

---

## 5. Cursor-Based Pagination (`list` Envelope)
All collection endpoints accept:
- `limit`: integer `1..100` (default `20`)
- `starting_after`: resource ID cursor for next page
- `ending_before`: resource ID cursor for previous page

And return the standard Stripe `list` envelope:
```json
{
  "object": "list",
  "url": "/v1/inspections",
  "has_more": true,
  "data": [
    { "id": "ins_...", "object": "inspection", "...": "..." }
  ]
}
```

---

## 6. Expandable Relationships (`expand[]`)
Related resources are returned as their **string ID** by default (e.g., `"inspector": "usr_01J..."`) and can be expanded inline on any `GET`, `POST`, or `PATCH` endpoint using repeated `expand[]` query parameters:
- Single expand: `GET /v1/inspections/ins_123?expand[]=inspector`
- Multiple / nested expand: `GET /v1/inspections/ins_123?expand[]=inspector&expand[]=sections&expand[]=data.inspector`
- On list endpoints, prefix with `data.` (e.g., `GET /v1/inspections?expand[]=data.inspector`).
- Unrecognized expand paths return `400` (`invalid_request_error`, `code: "expand_invalid"`).

---

## 7. Idempotency Keys (`Idempotency-Key`)
All `POST` mutation endpoints support the optional HTTP header `Idempotency-Key: <unique-client-key>` (max 255 chars; recommended UUIDv4 generated per user action on mobile):
- Stored in PostgreSQL `idempotency_keys` table scoped by `(user_id, idempotency_key)` with a **24-hour TTL**.
- **Same key + same request payload hash:** replays the original HTTP status code and JSON body without re-executing the mutation (adds `Idempotent-Replayed: true` response header).
- **Same key + different request payload hash:** returns `400 Bad Request` with `error.type = "idempotency_error"`, `error.code = "idempotency_key_reused"`.
- **Concurrent in-flight request with same key:** returns `409 Conflict` with `error.type = "idempotency_error"`, `error.code = "lock_timeout"` (safe to retry).

---

## 8. Request Tracing & Stripe Error Envelope
- **Every HTTP response** (success or error) includes `X-Request-Id: req_01J...`.
- **All error responses** use the standard Stripe `{ "error": { ... } }` JSON envelope:

```json
{
  "error": {
    "type": "invalid_request_error",
    "code": "parameter_missing",
    "message": "Missing required param: property_address.",
    "param": "property_address",
    "request_id": "req_01JFW9X2K8M3N4P5Q6R7S8T9VA"
  }
}
```

### Standard Error Types
| HTTP Status | `error.type` | Typical `error.code` examples |
| :---: | :--- | :--- |
| `400` | `invalid_request_error` | `parameter_missing`, `parameter_invalid`, `file_too_large`, `photo_limit_exceeded`, `expand_invalid` |
| `400` | `idempotency_error` | `idempotency_key_reused` |
| `401` | `authentication_error` | `invalid_credentials`, `token_expired`, `account_deactivated` |
| `403` | `permission_error` | `forbidden`, `password_change_required`, `non_draft_delete_forbidden` |
| `404` | `invalid_request_error` | `resource_missing` |
| `409` | `conflict_error` / `idempotency_error` | `email_already_exists`, `last_admin_protected`, `lock_timeout` |
| `500` | `api_error` | `internal_error` |
