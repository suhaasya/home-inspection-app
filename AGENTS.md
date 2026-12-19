# Engineering Rules

These rules apply across the entire repository (`backend/`, `mobile/`, `docs/`).

## 1. Root-Cause Fixes Only (No Quick Fixes / Band-Aids)
- Never apply band-aid patches to mask symptoms (e.g., `setTimeout` hacks, `useEffect` sync patches, silent `catch` blocks, widening types to `any`, disabling lint/tests, or adding redundant null guards instead of fixing why a value is null).
- Always trace bugs to their actual root cause and fix them cleanly at the source.

## 2. Banned Anti-Patterns

### React / NitroUI (`mobile/`)
- **No `useEffect` to patch or sync state or handle user events.** Compute derived values during render, trigger side effects in event handlers, and reset state with `key`. Use `useEffect` strictly for external system synchronization (native listeners, timers, abortable subscriptions).
- **No duplicating props into `useState`** (keep a single source of truth).
- **No `any`, `@ts-ignore`, `@ts-expect-error` without justification, or silent `catch {}`.**
- **No raw `fetch` or business logic inside screen components.** Route all API calls through `src/api/` and feature hooks.

### Java 21 / Spring Boot 3 (`backend/`)
- **No field injection (`@Autowired` on fields).** Always use constructor injection with `private final` fields.
- **No exposing JPA `@Entity` classes in controllers** (neither as request bodies nor responses). Always use explicit DTO records.
- **No `FetchType.EAGER` and no Open-Session-in-View (`spring.jpa.open-in-view=false`).** Fetch needed associations explicitly with `JOIN FETCH` or `@EntityGraph` to avoid N+1 queries.
- **No `ddl-auto=update` or `create`.** All schema changes must be Flyway migrations (`spring.jpa.hibernate.ddl-auto=validate`).
- **No business logic in Controllers or Repositories.** Keep domain rules and transactions in `@Service` classes.
- **No `@Transactional` on private methods, no self-invocation (`this.txMethod()`), and no holding DB transactions open across slow external I/O** (S3/MinIO uploads or `typst` subprocess runs).
- **No swallowing exceptions, no `System.out.println`, no ad-hoc `Map<String, Object>` error responses.** Throw typed domain exceptions handled by `@RestControllerAdvice` into the standard `{ error }` JSON envelope.

## 3. Ban 99% of Code Comments
- Write self-documenting code (clear names, small functions, explicit types) instead of comments.
- **Forbidden:** narration comments (`// fetch user`, `// validate input`), section banner dividers, commented-out code, and boilerplate Javadoc/TSDoc that merely repeats names/types.
- **Allowed (~1% exception):** only when explaining a non-obvious **why** that cannot be expressed in code (e.g., a subtle concurrency invariant, an OS/library bug workaround, a security constraint, or a deliberate trade-off).

## 4. No Unsolicited Markdown Files
- Never create new `.md` files (walkthroughs, summaries, notes, or reports) just to explain your work or make a point — communicate concisely in chat instead.
- Only create or edit Markdown files when explicitly requested by the user or when updating an established living project doc (such as `docs/TESTING-FEATURE-MAP.md`).

## 5. Maintain the Feature Map for Testing
- Keep [docs/TESTING-FEATURE-MAP.md](./docs/TESTING-FEATURE-MAP.md) up to date whenever a screen, route, role permission, or user flow is added or changed (use the `feature-test-map` skill).
