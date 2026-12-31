# Kagami Public Site (`ui`)

Personal site built with Vue 3 + TypeScript + Vite (`<script setup>` SFCs, Vue Router, Pinia, `markdown-it`, zero component libraries). The article list shows published posts from the backend `/api/posts` first, then appends bundled Markdown fallback posts from `src/content/posts`, paginated at 10 per page.

## Commands

```bash
npm install
npm run dev        # dev server at http://localhost:5173
npm run build      # vue-tsc -b type check + Vite production build
npm run preview    # preview production build
```

## Layout

```text
src/
├── main.ts                  # imports global styles, registers Pinia & Vue Router, mounts App
├── config.ts                # single build-time switch `backendEnabled` from VITE_BACKEND_ENABLED
├── App.vue                  # keeps AppHeader, RouterView (with unified dblclick-to-expand), and VinylPlayer mounted
├── router/
│   └── index.ts             # routes: / (HomeView), /posts/:slug (ArticleDetailView), fallback -> /
├── assets/                  # theme-swapping avatars (avatar-light.png, avatar-dark.png)
├── content/posts/           # local Markdown articles with YAML-style frontmatter
├── data/
│   ├── types.ts             # Article, ArticleBody, Frontmatter, ParsedMarkdown
│   ├── frontmatter.ts       # minimal `---` frontmatter parser
│   ├── markdown.ts          # markdown-it renderer (html: false, linkify: true, breaks: true)
│   ├── api/
│   │   ├── client.ts        # R<T> fetch client, get/post helpers, ErrorCode const, Bearer token, ApiError, 10002 hook
│   │   ├── auth.ts          # typed /api/login, /api/register, /api/me endpoints + DTOs
│   │   └── posts.ts         # typed GET /api/posts (paged) and /api/posts/{slugOrId} + DTOs
│   └── sources/
│       ├── index.ts         # article data-source facade selected by backendEnabled (backend API vs bundled Markdown)
│       ├── local.ts         # eager import.meta.glob(?raw) loader for src/content/posts/*.md
│       └── remote.ts        # backend post mapper (single page fetch, tag/date normalization, 20001 -> not found)
├── stores/
│   ├── articles.ts          # async article page + detail loader, page navigation state, loading/error/not-found states
│   ├── audio.ts             # shared <audio> engine, drag scrubbing, keyboard seek, and Media Session API
│   ├── auth.ts              # JWT session, /api/me restore, login/register/logout, auth modal state
│   ├── player.ts            # player form ('expanded' | 'mini') and home listening-desk platter slot rect
│   ├── playlist.ts          # track queue from /playlist.json (R2 URLs, retryable), index & loop mode
│   └── theme.ts             # isDark flag, toggles html.dark
├── utils/
│   └── storage.ts           # safe localStorage read/write helpers
├── styles/tokens.css        # afternoon light & dusk dark OKLCH palette, glass surfaces, offline CJK/Latin font stacks, motion tokens
├── style.css                # reset, base typography, ambient backdrop, .selectable opt-in, root scroll lock, reduced-motion base
├── views/
│   ├── HomeView.vue         # afternoon listening desk (stage vinyl slot + track console + inline queue) + 1080px shelf
│   └── ArticleDetailView.vue # route-driven Markdown reader (.selectable, reading progress hairline)
└── components/
    ├── VinylPlayer.vue      # persistent vinyl morph shell: home desk platter slot <-> full-screen immersive stage
    ├── TransportControls.vue # shared prev/play-pause/next circular transport buttons (desk & stage variants)
    ├── AppHeader.vue        # fixed book-header nav (frosted on scroll/detail) + account button/menu
    ├── AuthModal.vue        # login/register dialog with mode switch (one form at a time), z-index 60
    ├── ArticleList.vue      # numbered hairline article index reading from useArticlesStore()
    └── ProfileCard.vue      # quiet desk corner with cross-fading day/dusk avatar and contact link

public/
├── playlist.json            # 8-track queue pointing to Cloudflare R2 (r2.kagami.im)
└── favicon.svg
```

## Architecture & Conventions

### Design Tokens & Layout
- **Afternoon & Dusk OKLCH (`src/styles/tokens.css`)**: Light mode uses warm ivory paper surfaces with sky-blue (`--color-primary`) and warm amber (`--color-accent-warm`) accents; dark mode shifts to soft slate-blue dusk (never harsh pure black). `:root` and `:root.dark` share identical semantic token names, so components never branch on theme mode.
- **Strict token rule**: no hex colors or `color-mix()` in components — tune colors only in `tokens.css`.
- **Offline typography**: `--font-serif`, `--font-sans`, and `--font-mono` use local CJK + Latin system stacks with `tabular-nums` for track numbers, timestamps, and dates (zero external font CDN requests).
- **Theme persistence**: `useThemeStore` persists `kagami-ui:dark` (via `utils/storage.ts`) and toggles `html.dark`; an inline pre-paint script in `index.html` applies it before first paint (falling back to `prefers-color-scheme`) to prevent FOUC.
- **Reduced motion**: views, transitions, and `VinylPlayer` respect `@media (prefers-reduced-motion: reduce)` by disabling blur/translate reveals and vinyl spin.

### State, Routing & Data Layer
- **Vue Router (`src/router/index.ts`)**: `/` renders `HomeView`, `/posts/:slug` renders `ArticleDetailView`, and `scrollBehavior` restores `savedPosition` on back/forward navigation.
- **Pinia setup stores (`src/stores/`)**:
  - `articles.ts` — async `loadArticles()` / `setPage(page)` / `loadArticleBySlug(slug)` with `listStatus` (`'idle' | 'loading' | 'ready' | 'error'`) and `detailStatus` (`'idle' | 'loading' | 'ready' | 'not-found' | 'error'`); holds only the current page in `articles`, plus `totalArticles`, `currentPage`, and `totalPages`. Requests are guarded against out-of-order responses.
  - `audio.ts` — single `<audio>` playback controller bound by `VinylPlayer` and shared with `HomeView`.
  - `player.ts` — `form` (`'expanded'` on first visit to `/`, persisted as `kagami-ui:player-form`, always `'mini'` on inner routes) and `stageDockRect` measured from `HomeView`.
  - `playlist.ts` — fetches `/playlist.json` via `loadPlaylist()` (retryable) with R2 media URLs, tracks `status` (`'loading' | 'ready' | 'error'`), `index`, and `loopMode` (`'all' | 'one'`), persisted as `kagami-ui:playlist-state`.
  - `theme.ts` — `isDark` (`kagami-ui:dark`).
- **Backend switch (`VITE_BACKEND_ENABLED`)**: `src/config.ts` exposes the single build-time `backendEnabled` flag read by every backend-dependent feature, so a static deployment needs one switch instead of one variable per feature. `true` enables the backend article source, auth session restore, and account UI; unset/anything else keeps the site static-only (bundled posts, no API calls, login entry hidden).
- **Article source**: components only talk to `useArticlesStore()`, which reads async functions from `src/data/sources/index.ts`:
  - `backendEnabled === false` — bundled Markdown files in `src/content/posts` only (pinned-first, then newest), paginated client-side; no backend request is made for articles, so static hosting (Cloudflare Pages) works with zero backend.
  - `backendEnabled === true` — backend only: `getArticlePage(page, size)` maps 1:1 to `/api/posts?page=N&size=10` (bundled posts never participate), and `getArticleDetail(slug)` calls `/api/posts/{slugOrId}` once, mapping `20001` to `null` -> `not-found`. Backend failures surface through the list/detail `error` states with retry.
  - Switch via env at build time, e.g. `VITE_BACKEND_ENABLED=true npm run dev`, a `.env.local` copied from `.env.example`, or a Cloudflare Pages environment variable; no branch divergence is needed.

### Persistent Vinyl Player
- **Never unmounts**: `App.vue` mounts `AppHeader`, `<RouterView />`, and `VinylPlayer` side by side so playback survives form morphs and route transitions.
- **Two visual states**:
  - *Home desk (`form === 'mini'`)*: `HomeView` measures `.vinyl-stage-slot` via `ResizeObserver` (observing both the desk container and platter slot) + rAF-throttled scroll and reports coordinates to `usePlayerStore().setStageDockRect()`. The vinyl sits directly on the transparent slot with zero scroll lag and scrolls cleanly beneath the fixed `AppHeader`; on inner routes the visual vinyl hides immediately while audio continues playing.
  - *Immersive stage (`form === 'expanded'`)*: on the home page only, double-clicking blank page space (or clicking "沉浸" on the desk) opens the full-screen stage with `html.player-expanded { overflow: hidden }`, transport controls, and veils the underlying view; double-clicking anywhere on the stage returns to the desk.
- **Global selection rule**: because double-click is a global gesture, `body` sets `user-select: none`; opt reading content (such as `ArticleDetailView`'s `.detail-article` and track titles) back in with `.selectable`, and add `@dblclick.stop` on interactive panels.

### Authentication & API Client
- **API origin**: `ui/src/data/api/client.ts` resolves the origin from `VITE_API_BASE_URL` (inlined at build time); when unset, dev falls back to `http://localhost:8080` and production builds to `https://backend.kagami.im` (Docker `ARG VITE_API_BASE_URL` overrides). There is no Vite proxy, so dev requests go cross-origin to `/api/*` exactly like production and backend CORS must allow the frontend origin (`http://localhost:5173` in `dev`, `https://kagami.im` in `prod`).
- **Client (`src/data/api/client.ts`)**: exposes `get<T>(path)` / `post<T>(path, payload)` over a single private `request`, unwraps `R<T>` (`ErrorCode.SUCCESS` → `data`, else throws `ApiError`), attaches `Authorization: Bearer` from `kagami-ui:auth-token`, and maps codes to Chinese messages via `friendlyMessage`. `ErrorCode` mirrors backend `ErrorCode.java`; client-local failures use negative codes so they never collide. Only `ErrorCode.UNAUTHORIZED` (`10002`) triggers the `onUnauthorized` hook — login's `10001` (`INVALID_CREDENTIALS`) shares HTTP 401 and must not clear a valid session.
- **Session (`src/stores/auth.ts`)**: `restore()` runs asynchronously at startup in `main.ts` (`/api/me` with the stored token); status is `'idle' | 'restoring' | 'authenticated' | 'anonymous'`. Token persists in `localStorage` (`kagami-ui:auth-token`); `10002` on any active request clears the session and opens the login modal with an expiry notice, while a stale token at startup is cleared silently.
- **UI**: `AppHeader` hides the account entry entirely when `backendEnabled` is false; otherwise it shows an icon (opens `AuthModal`), a placeholder during `restoring`, or a nickname-initial button with a dropdown menu. `useAuthStore.restore()` no-ops when `backendEnabled` is false (status stays `'anonymous'`, no `/api/me` call), and `openModal()` is guarded the same way. `AuthModal` renders one form at a time via `modalMode`, validates against backend constraints, and registers by calling `register` then `login`. It sits at `z-index: 60` above the immersive vinyl stage (`40`) and uses `@dblclick.stop` plus `user-select: text` on inputs.

## Pending Work

Additional navigation pages (archives, tags), search, and comments UI are not done yet. The article list supports both bundled and backend `/api/posts` (10 per page) behind `VITE_BACKEND_ENABLED`; remaining Article adaptations are backend-side tags filtering UI and author display.
