# Kagami

A full-stack personal site and content backend: stateless RS256 JWT authentication, Markdown posts & tags (public read + author management APIs), two-level comments with moderation, and a Vue 3 public frontend (`ui/`).

## Project Status

Shipped:

1. **User system** — registration, login, RS256 JWT auth, `/api/me`, per-IP rate limiting
2. **Content model** — `posts` / `tags` / `post_tags`, public read API, author management API (drafts, explicit publish, edit, delete), pagination envelope
3. **Post extras** — pinned posts, word count, and reading time computed on write
4. **Comments** — two-level threads (public read, signed-in write, author hide/unhide/delete) + Testcontainers/MockMvc integration suite (9 tests)
5. **Public frontend (`ui/`)** — afternoon light & dusk dark OKLCH design system, offline CJK/Latin typography, listening-desk home layout with inline track queue and numbered article index (bundled Markdown or backend `/api/posts`, gated by the single `VITE_BACKEND_ENABLED` switch behind `src/data/sources`), reading-progress Markdown detail view, and an always-mounted morphing vinyl player streaming from Cloudflare R2

6. **Frontend auth (`ui/`)** — login/register dialog, JWT session restore via `/api/me`, typed `R<T>` API client, and build-time `VITE_API_BASE_URL` (unset falls back to `http://localhost:8080` in dev and `https://backend.kagami.im` in production) with CORS allowing the frontend origin

Next up: PostgreSQL full-text search, views/likes, archives/tags/search pages, comments UI, and wiring `ui/` content to the live backend API.

## Tech Stack

- **Backend (`src/`)**: Java 25, Spring Boot 4.1.0 (Web MVC, Validation, Security, Flyway), Nimbus JOSE JWT 10.9.1 (RS256), Bucket4j 8.21.0 + Caffeine, MyBatis-Plus 3.5.17, PostgreSQL 18, Lombok, JUnit 5 + Testcontainers 1.21.4 + MockMvc
- **Public frontend (`ui/`)**: Vue 3, TypeScript 6, Vite 8, Vue Router, Pinia 4, `markdown-it` (zero component libraries), OKLCH design tokens
- **Infrastructure**: Docker Compose (`postgres:18.4`), Cloudflare R2 (`r2.kagami.im`) for player media

## Project Layout

```text
kagami/
├── src/main/java/im/kagami/
│   ├── common/        # R envelope, PageResponse, GlobalExceptionHandler/ErrorCode, CurrentUser, Clock
│   ├── data/          # MyBatis-Plus pagination plugin, AuditMetaObjectHandler
│   ├── security/      # JWT filter/keys, AuthController, @AnonymousAccess, @RateLimit (Bucket4j)
│   ├── user/          # users table, /api/me, shared AuthorSummaryResponse
│   ├── post/          # posts/tags tables, public read API, author management API
│   ├── comment/       # two-level comment threads, public & moderation APIs
│   └── KagamiApplication.java
├── src/main/resources/
│   ├── application{,-dev,-prod}.yml
│   ├── db/migration/  # Immutable Flyway scripts: V1 users → V2 posts/tags → V3 post extras → V4 comments
│   ├── mapper/        # MyBatis XML mappers (User, Post, Tag, PostTag)
│   └── keys/          # RSA key pair (private_key.pem is gitignored)
├── src/test/java/im/kagami/
│   ├── comment/       # CommentApiControllerTest (Testcontainers + MockMvc)
│   └── security/      # Unit tests for JWT, @AnonymousAccess, and @RateLimit
├── ui/                # Vue 3 public site (see ui/README.md)
├── docker/            # Multi-stage backend & frontend Dockerfiles, frontend nginx.conf
├── compose.yaml       # Local PostgreSQL 18.4
├── compose.prod.yaml  # Production frontend + backend + PostgreSQL stack
├── .env.prod.example  # Production Compose template (copy to .env.prod.local)
├── docs/              # learning-guide.md (design notes & pitfalls), mock_data.sql
└── pom.xml
```

## Getting Started

Prerequisites: JDK 25, Docker, Node.js >= 20.19 (Vite 8).

1. **Start PostgreSQL**:
   ```bash
   docker compose up -d postgres
   ```
   Defaults: `localhost:5432`, DB/user/password `kagami` / `kagami` / `123456` (override via `.env`).

2. **Generate RSA key pair** (placed under `src/main/resources/keys/`; `private_key.pem` is not tracked):
   ```bash
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private_key_pkcs1.pem
   openssl pkcs8 -topk8 -inform PEM -outform PEM -in private_key_pkcs1.pem -out private_key.pem -nocrypt
   openssl rsa -in private_key_pkcs1.pem -pubout -out public_key.pem
   ```

3. **Run backend** (`dev` profile by default, listens on `http://localhost:8080`, Flyway auto-migrates):
   ```bash
   ./mvnw spring-boot:run      # Windows: mvnw.cmd spring-boot:run
   ```

4. **Run public frontend** (`http://localhost:5173`; reads bundled Markdown by default — copy `ui/.env.example` to `ui/.env.local` to use the local backend):
   ```bash
   cd ui && npm install && npm run dev
   ```

5. **Load mock data (optional)**:
   ```bash
   psql -h localhost -U kagami -d kagami -f docs/mock_data.sql
   ```
   Seeds 1,000 users (`user0001`–`user1000`, password `12345678`), 40 posts (with V3 extras), 10 tags, and sample comment threads.

## API Overview

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/api/register` | Anonymous | Register (`username`, `password`, `nickname`) |
| POST | `/api/login` | Anonymous | Log in, returns `{ accessToken, expiresIn }` |
| GET | `/api/me` | JWT | Current signed-in user |
| GET | `/api/ciallo` | Anonymous | Easter egg |
| GET | `/api/posts` | Anonymous | Published posts, paginated (`page`, `size`, `tag`) |
| GET | `/api/posts/archives` | Anonymous | All published posts in minimal form |
| GET | `/api/posts/{slugOrId}` | Anonymous | Published post detail (numeric = id, else slug) |
| GET | `/api/tags` | Anonymous | All tags with published-post counts |
| GET | `/api/manage/posts` | JWT | Own posts, paginated (`status`, `keyword`) |
| GET | `/api/manage/posts/{id}` | JWT | Own post for editing, any status |
| POST | `/api/manage/posts` | JWT | Create draft |
| PUT | `/api/manage/posts/{id}` | JWT | Update editable fields (publish state untouched) |
| POST | `/api/manage/posts/{id}/publish` | JWT | Publish draft (idempotent) |
| DELETE | `/api/manage/posts/{id}` | JWT | Delete own post |
| GET | `/api/posts/{slugOrId}/comments` | Anonymous | Visible two-level comment threads |
| POST | `/api/posts/{slugOrId}/comments` | JWT | Create top-level comment or reply |
| GET | `/api/manage/comments?postId` | JWT | All comments on author's post (moderation) |
| POST | `/api/manage/comments/{id}/hide` | JWT | Hide comment (post author) |
| POST | `/api/manage/comments/{id}/unhide` | JWT | Unhide comment (post author) |
| DELETE | `/api/manage/comments/{id}` | JWT | Delete comment (comment or post author) |

All responses are wrapped by `ResultWrapperAdvice` as `{ "code": 200, "msg": "success", "data": ... }` (business error codes: `1xxxx` user/auth, `2xxxx` content/comments, `9xxxx` common/system). Pass JWT via `Authorization: Bearer <token>`.

## Auth & Rate Limiting

- **Auth**: Stateless RS256 JWT (`jwt.expiration-in: 900`s, no refresh; `iss`, `RS256`, and expiration validated via injected `Clock`); sessions and CSRF are disabled, CORS allows only `kagami.cors.allowed-origins` (Bearer auth, no credentials). Endpoints annotated with `@AnonymousAccess` are collected at startup by `AnonymousUrlCollector` as exact `(HttpMethod, pattern)` pairs; all other routes require JWT. Passwords use BCrypt (strength 10); only `users.status = 0` (active) can log in.
- **Rate limiting**: `@RateLimit` + Bucket4j token buckets per HTTP method, route pattern, and client IP (`X-Forwarded-For` aware; the edge proxy must overwrite the incoming header): login 3/min, register 3/min, ciallo 6/min, public posts/tags 120/min, public comments GET 60/min / POST 30/min, manage posts 30/min. Returns `429` with `R` body and `Retry-After`. Buckets live in Caffeine (`kagami.rate-limit.backend: local`, max 10,000 entries) behind `BucketProvider` for future Redis swap.

## Configuration

| Environment variable | Purpose | Default |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Active profile (`dev` / `prod`) | `dev` |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | Database address (`prod`) | `localhost` / `5432` / `kagami` |
| `DB_USERNAME` / `DB_PASSWORD` | Database credentials (`prod`) | `kagami` / `123456` |
| `JWT_PRIVATE_KEY_LOCATION` / `JWT_PUBLIC_KEY_LOCATION` | External RSA PEM paths (`prod`) | `classpath:keys/{private,public}_key.pem` |
| `POSTGRES_*` | Container bootstrap (`compose.yaml`) | `kagami` / `123456` |
| `KAGAMI_CORS_ALLOWED_ORIGINS` | Comma-separated browser origins allowed by CORS | `https://kagami.im` (`dev` also adds `http://localhost:5173`) |
| `VITE_API_BASE_URL` | Frontend API origin baked at build time (`ui/src/data/api/client.ts`; falls back to `http://localhost:8080` in dev and `https://backend.kagami.im` in production builds; override via env or Docker build arg) | `http://localhost:8080` (dev) / `https://backend.kagami.im` (prod) |
| `VITE_BACKEND_ENABLED` | Frontend master switch baked at build time: `true` enables all backend-backed features (posts API, auth session/UI); anything else keeps the site static-only (bundled posts, no API requests) | `false` (Docker frontend build defaults to `true`) |
| `POSTGRES_PASSWORD` / `JWT_*_KEY_FILE` | Required prod Compose inputs (`.env.prod.local`) | *(unset, fails fast)* |

Production notes: set `SPRING_PROFILES_ACTIVE=prod`, point `JWT_*_KEY_LOCATION` to mounted PEM files outside the JAR (e.g. `file:/etc/kagami/private_key.pem`), and baseline Flyway manually (`baseline-on-migrate: false` in prod).

### Production Deployment

```bash
cp .env.prod.example .env.prod.local   # set POSTGRES_* and JWT_*_KEY_FILE paths; .env.*.local is gitignored
docker compose -f compose.prod.yaml --env-file .env.prod.local up -d
```

`compose.prod.yaml` binds frontend (`127.0.0.1:8081`) and backend (`127.0.0.1:8080`) to loopback only. Host Nginx terminates TLS, proxies `/api/*` to the backend and site routes to the frontend, and overwrites `X-Forwarded-For` so `@RateLimit` sees the real client IP. The published frontend image uses the production API default `https://backend.kagami.im` from `ui/src/data/api/client.ts` (override with `docker build --build-arg VITE_API_BASE_URL=...` for custom images; `VITE_BACKEND_ENABLED` defaults to `true` in the frontend Dockerfile, pass `--build-arg VITE_BACKEND_ENABLED=false` for a static-only image) and serves music exclusively from Cloudflare R2 (`ui/public/playlist.json`); `.dockerignore` excludes all `.env*` files, `ui/public/audio`, and private keys from build contexts.

## Common Commands

```bash
# Backend (use mvnw.cmd on Windows)
./mvnw compile                  # Compile check
./mvnw test                     # Run tests (requires Docker for Testcontainers)
./mvnw clean package            # Build executable JAR

# Public frontend (inside ui/)
npm run dev                     # Dev server at http://localhost:5173
npm run build                   # vue-tsc type check + production build
npm run preview                 # Preview production build

# Database
docker compose ps               # Container status
docker compose down             # Stop, keeping volume
docker compose down -v          # Stop and wipe volume (Flyway re-runs V1)
```

## Further Reading

- Public frontend architecture: [ui/README.md](ui/README.md)
- Design notes & pitfalls: [docs/learning-guide.md](docs/learning-guide.md)
