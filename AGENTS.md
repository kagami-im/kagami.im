# Kagami — Agent Guidelines

## 1. Context Routing

Read only the entry points relevant to your task—NEVER scan the repo blindly:

- **Backend / API**: `README.md` (API Overview) + target package (`user` / `post` / `comment` / `security`) + `common/exception/ErrorCode.java`
- **Database**: latest `src/main/resources/db/migration/V*.sql` + `docs/mock_data.sql`
- **Frontend**: `ui/README.md` + `ui/src/styles/tokens.css` + target `stores/` / `views/`
- **Past pitfalls**: "踩坑总表" and "知识点地图" at the end of `docs/learning-guide.md`

## 2. Principles & Guardrails

- **Scope**: Touch only files directly required for the task. No drive-by refactoring.
- **Naming & comments**: Express intent through clear naming and decomposition; NEVER comment obvious code. Comment ONLY non-obvious rationale, edge cases, workarounds, or public contracts. Delete stale comments when editing.
- **Backend conventions**: Controllers return raw DTOs (auto-wrapped in `R<T>` by `ResultWrapperAdvice`); throw `BusinessException(ErrorCode.*)` for domain errors; inject `common/time/Clock` (NEVER call `Instant.now()` or `OffsetDateTime.now()`).
- **IDs & migrations**: Numeric IDs sent to browsers MUST be `< 2^53` (`@TableId(type = IdType.AUTO)` on `bigserial`) or serialized as strings. Applied Flyway migrations (`V*.sql`) are strictly immutable (including comments); schema changes require a new versioned migration plus synced entities, Mappers, and `docs/mock_data.sql`.
- **Security**: NEVER commit secrets or private keys. Explicitly report the impact of any change to auth, `@AnonymousAccess`, or `@RateLimit`.
- **Frontend styling**: Zero third-party UI libraries in `ui/`. NEVER hardcode hex values or `color-mix()`; consume OKLCH semantic tokens from `ui/src/styles/tokens.css` only.
- **Frontend interaction & media**: `body` sets `user-select: none` for the double-click player gesture—add `.selectable` to readable content and `@dblclick.stop` to interactive controls as needed. Keep article I/O behind `ui/src/data/sources/`. Serve all music from Cloudflare R2 (`ui/public/playlist.json`); NEVER commit large media.

## 3. Verification, Docs & Git

- **Required checks** (`mvnw.cmd` on Windows):
  - Backend: `./mvnw compile`; run `./mvnw test` for logic or API changes (`security/` unit tests need no Docker; `CommentApiControllerTest` requires Docker).
  - Frontend (`ui/`): `npm run build` (`vue-tsc -b` + Vite build).
- **Doc sync (when relevant)**:
  - APIs, error codes, dependencies, setup, or milestones → `README.md`
  - `ui/` layout, stores, tokens, or interaction rules → `ui/README.md`
  - Non-obvious pitfalls or trade-offs → append to "踩坑总表" in `docs/learning-guide.md` (domain / pitfall / one-line lesson / verified repo path)
- **Git**: NEVER commit unless explicitly asked. After verification, output a concise change summary and a suggested Conventional Commit (`feat` / `fix` / `docs` / `polish` / `refactor` / `test`) with a body explaining what changed and why.

## 4. Language

- **English**: Code, comments, commit messages, `AGENTS.md`, `README.md`, `ui/README.md`.
- **Chinese**: `docs/learning-guide.md`, `ui/` public copy and user-facing messages, and chat replies (unless the user writes in another language).
