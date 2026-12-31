# Kagami 架构笔记与踩坑指南

> 本文记录**当前仓库**（Spring Boot 后端 + Vue 3 公开站 `ui/`）的核心架构决策、演进脉络与真实踩坑记录。面向人类复盘与 AI 按需查坑（AI 开发时可直接跳至末尾「踩坑总表」与「知识点地图」）。

---

## 系统全景

```text
┌──────────────────┐        ┌──────────────────────────────────────┐
│ 浏览器 / 前端     │        │       Spring Boot 后端 (:8080)        │
│ ui/ (:5173)      │  JWT   │  ├─ /api/register /login /me         │
│ (当前读本地 MD，  ├──────► │  ├─ /api/posts/**  公开读(匿名+限流)  │
│  后续接真实 API)  │        │  ├─ /api/manage/posts/** 管理(JWT)    │
└──────────────────┘        │  ├─ /api/**/comments 评论(读匿名/写JWT)│
                            │  └─ ResultWrapperAdvice 统一信封      │
                            └──────────────┬───────────────────────┘
                                           │ MyBatis-Plus / Flyway
                            ┌──────────────▼───────────────────────┐
                            │        PostgreSQL 18.4 (:5432)       │
                            │   users / posts / tags / post_tags   │
                            │            / comments                │
                            └──────────────────────────────────────┘
```

### 核心选型取舍

| 选型 | 理由 | 放弃的方案 |
| --- | --- | --- |
| `bigserial` 主键 | ID 经 JSON 往返浏览器，必须落在 JS 安全整数（`< 2^53`）内 | MyBatis-Plus 默认雪花 ID（踩坑 #1） |
| 无状态 RS256 JWT | 前后端分离、服务端无会话状态、公私钥分离 | HttpSession |
| 显式 `/publish` 端点 | 防止编辑保存时误触发布；首次发布经 `Clock` 写 `published_at` 且幂等 | `PUT` 请求携带 `status` |
| 原始 Markdown 入库 | 后端不背解析器，渲染权交给前端，换渲染器不动数据 | 后端存渲染后 HTML |
| 原生控件 + OKLCH Token | 页面精简，避免组件库“后台脸”与自定义视觉对抗 | naive-ui / Vuetify 等重型组件库 |

---

## 模块设计要点

### 1. 基础骨架（`common/`、`data/`）
- **统一响应信封**：Controller 返回裸 DTO，`ResultWrapperAdvice` 自动包 `R<T>{code, msg, data}`；`ErrorCode` 按首位分域（`1xxxx` 用户、`2xxxx` 内容/评论、`9xxxx` 系统）。
- **单一时间写入方**：业务时间统一注入 `common/time/Clock`，审计字段由 `AuditMetaObjectHandler` 填充，数据库不写触发器。
- **异常收口**：`BusinessException` 与框架校验/系统异常统一在 `GlobalExceptionHandler` 处理。

### 2. 用户与安全（`security/`、`user/`）
- **声明式匿名放行**：`@AnonymousAccess` 标注类或方法，`AnonymousUrlCollector` 启动时按 `(HttpMethod, pattern)` 精确收集并交由 `SecurityConfig` 放行，避免同路径写接口（如 `POST /api/posts/{slugOrId}/comments`）被兄弟 `GET` 放行连带敞口。
- **防枚举与密码**：登录失败统一提示“用户名或密码错误”；BCrypt（强度 10）存储哈希；仅 `users.status = 0`（`User.STATUS_ACTIVE`）允许登录；JWT 签发与校验统一注入 `Clock`，校验签名、`RS256` 算法、`iss` 与过期时间。
- **限流**：`@RateLimit` + Bucket4j 按“HTTP 方法 + 路由模式 + 客户端 IP（支持 `X-Forwarded-For`）”限流；当前为 Caffeine 本地桶（`kagami.rate-limit.backend: local`），抽象了 `BucketProvider` 以便后续无缝切 Redis。

### 3. 内容模型（`post/`、Flyway `V2`–`V3`）
- **`slug` 可空唯一**：PG 唯一索引允许多个 `NULL`，无 slug 文章走 ID 访问；服务层拒绝纯数字 slug（避免与 ID 命名空间冲突）。
- **分页与防 N+1**：必须显式注册 MyBatis-Plus 分页插件（`MybatisPlusConfig`，依赖 `mybatis-plus-jsqlparser`）；列表查询为 `1 次分页 + 1 次 IN 查作者 + 1 次 IN 查标签`。
- **增量扩展（`V3`）**：`pinned`、字数、阅读时长在写入时一次算好；置顶索引 `(status, pinned desc, published_at desc)` 与 `ORDER BY` 对齐。

### 4. 两层评论与集成测试（`comment/`、Flyway `V4`、`src/test/`）
- **两层盖楼**：`parent_id` 为 `NULL`（顶层）或指向同文章的顶层评论（服务层强校验），无递归查询；自引用外键 `on delete cascade` 自动级联删除回复。
- **轻审核**：仅登录用户可评论，无待审状态；文章作者可隐藏/恢复（`status` 0/1）。隐藏顶层评论时回复在组装层一并隐藏，恢复即还原，不改回复状态。
- **真实库集成测试**：`CommentApiControllerTest` 使用 Testcontainers 拉起 `postgres:18.4` + Flyway 全量迁移 + `@Transactional` 自动回滚；测试内直接用 `JwtTokenProvider` 签发 Token 以避开登录限流。

### 5. 公开站前端（`ui/`）
- **午后 / 暮色 OKLCH Token**：`ui/src/styles/tokens.css` 以语义变量驱动午后浅色（暖象牙纸面 + 天空蓝主色 + 焦糖琥珀点缀）与暮色深色（柔和石板蓝）双主题，组件零硬编码颜色与零 `color-mix()`。
- **常驻黑胶播放器与路由**：`App.vue` 常驻 `AppHeader`、`<RouterView>` 与 `VinylPlayer`；首页通过 `ResizeObserver` + rAF 测量 `.vinyl-stage-slot` 坐标停靠唱片台，双击空白处可平滑形变至全屏沉浸舞台，切至文章详情页时隐藏视觉层但保持音频不中断；媒体流统一托管于 Cloudflare R2（`ui/public/playlist.json`）。
- **可替换数据层**：本地 Markdown（`ui/src/content/posts/`）经 `ui/src/data/sources/local.ts` 预加载，对组件只暴露 `useArticlesStore()`，后续接入 `/api/posts` 仅替换数据源并补 Vite `/api` 代理。

---

## 踩坑总表（按域速查）

| 域 | 坑 | 一句话教训 | 仓库位置 |
| --- | --- | --- | --- |
| 后端 | MP 默认雪花 ID（~2^63）超出 JS 安全整数，JSON 到浏览器被舍入导致按 ID 查询/发布失败（含 JWT `user_id`） | 会往返浏览器的数值 ID 必须 `< 2^53`（`@TableId(type = IdType.AUTO)` 对齐 `bigserial`）或序列化为字符串 | `src/main/java/im/kagami/post/domain/Post.java`、`src/main/java/im/kagami/security/jwt/JwtTokenProvider.java` |
| 后端 | MP 分页拦截器未注册时不报错，静默退化为 `total = 0` | 全局基础设施一次性配齐；MP 3.5.9+ 分页依赖拆在 `mybatis-plus-jsqlparser` | `src/main/java/im/kagami/data/config/MybatisPlusConfig.java`、`pom.xml` |
| 后端 | `LambdaQueryWrapper` 条件参数急切求值，`.like(cond, col, keyword.trim())` 在 `keyword` 为 null 时 NPE | 先归一化参数，再传入 wrapper | `src/main/java/im/kagami/post/service/PostService.java` |
| 后端 | `MetaObjectHandler` 不覆盖纯 wrapper 更新 | wrapper-only update 手动 `set(updatedAt)` | `src/main/java/im/kagami/post/service/PostService.java` |
| 后端 | LIKE 查询未转义通配符，`100%` 命中任意后缀 | 用户输入进 LIKE 前转义 `%`、`_`、`\` | `src/main/java/im/kagami/post/service/PostService.java` |
| 后端 | 匿名路径收集或限流 Key 忽略 HTTP 方法时，同路径 `GET`/`POST` 会互相放行或共用限流桶 | 匿名白名单按 `(HttpMethod, pattern)` 注册，限流 Key 包含 `request.getMethod()` | `src/main/java/im/kagami/security/config/AnonymousUrlCollector.java`、`src/main/java/im/kagami/security/ratelimit/RateLimitInterceptor.java` |
| 后端 | 反向代理下限流桶按代理 IP 共享 | 反向代理必须转发并覆写 `X-Forwarded-For` | `src/main/java/im/kagami/security/ratelimit/RateLimitInterceptor.java` |
| 后端 | Boot 4 测试分包：`@AutoConfigureMockMvc` 移至 `spring-boot-starter-webmvc-test`，Jackson 3 包名为 `tools.jackson`，Testcontainers 1.x 需显式版本 | 升级 Boot 4 注意测试 starter 拆分与 Jackson 3 包路径 | `pom.xml`、`src/test/java/im/kagami/comment/CommentApiControllerTest.java` |
| 后端 | 集成测试无 `@Transactional` 回滚导致用例间数据污染 | 测试类加 `@Transactional` 自动回滚隔离 | `src/test/java/im/kagami/comment/CommentApiControllerTest.java` |
| 后端 | `@Valid` 校验错误映射进 `R.data` | 前端字段标红依赖该结构，勿随意改动 | `src/main/java/im/kagami/common/exception/GlobalExceptionHandler.java` |
| 数据库 | 已应用的 Flyway 迁移修改任意字节（含注释）导致 checksum mismatch 启动失败 | 已应用的 `V*.sql` 严格不可变，变更一律新增迁移 | `src/main/resources/db/migration/` |
| 数据库 | 造数时无关联 `LATERAL` 只求值一次；同一 `SELECT` 两次 `random()` 产生脏数据 | 子查询须引用外层列；相关字段从同一随机源推导 | `docs/mock_data.sql` |
| 前端 | 全局双击手势下，双击空白处触发浏览器选词高亮无关文本 | `body` 默认 `user-select: none`，仅对阅读正文与曲目标题加 `.selectable` 白名单 | `ui/src/style.css` |
| 前端 | 唱片停靠位受滚动与异步歌单撑高影响，纯 CSS 坐标易偏移或滞后 | `HomeView` 用 `ResizeObserver`（同时观察唱片台与槽位）+ rAF 节流上报 `stageDockRect`，仅切换形态时开启 680ms 过渡 | `ui/src/views/HomeView.vue`、`ui/src/components/VinylPlayer.vue` |
| 前端 | 形变两端含 `auto` 时无法 CSS 插值导致瞬移 | 两端用同一组可插值 longhand，旋转动画放子元素避免争抢 `transform` | `ui/src/components/VinylPlayer.vue` |
| 前端 | `pointer-events: none` 不阻止事件冒泡，子控件双击误触祖先手势 | 可交互子控件显式加 `@dblclick.stop` | `ui/src/components/VinylPlayer.vue`、`ui/src/App.vue` |
| 前端 | 进度条拖拽被系统打断缺少 `pointercancel`，或 Media Session `play`/`pause` 共用 `togglePlay` 导致状态反相 | 拖拽绑定 `@pointercancel` 释放 `scrubbing`；Media Session 分别绑定显式 `play`/`pause` | `ui/src/stores/audio.ts`、`ui/src/views/HomeView.vue` |
| 前端 | 文章区既要能在无后端的云静态托管（Cloudflare Pages）显示打包文章，又要能在后端上线后改读接口；登录等后端功能若各自加开关会越加越乱 | 用唯一的构建期总开关 `VITE_BACKEND_ENABLED`（`ui/src/config.ts` 的 `backendEnabled`，Vite/Pages 默认关闭、前端 Dockerfile 默认 `true`）：关闭时只读打包 Markdown 且不发任何后端请求、隐藏登录入口并跳过会话恢复；开启后文章走 `/api/posts`（每页 1:1 请求）并启用登录；`20001` 映射为 `not-found` | `ui/src/config.ts`、`ui/src/data/sources/index.ts`、`ui/src/stores/auth.ts`、`ui/src/components/AppHeader.vue` |
| 前端 | 重构模板遗漏 `ref` 绑定（`progressElRef`），拖动/seek 静默失效 | 改模板逐项核对 ref；静默 no-op 需靠运行时 DOM 验证定位 | `ui/src/views/HomeView.vue` |
| 前端 | 展开态全屏舞台背后页面仍可滚动，且 `scrollbar-gutter` 露出异色条 | 滚动锁挂根元素 `html.player-expanded { overflow: hidden; background: var(--color-intro-bg) }`，配合 `scrollbar-gutter: stable` 零回流 | `ui/src/stores/player.ts`、`ui/src/style.css` |
| 前端 | `body` 的 `user-select: none` 会继承进弹窗 `<input>`，导致表单文字无法选中编辑 | 输入框显式 `user-select: text` | `ui/src/components/AuthModal.vue`、`ui/src/style.css` |
| 前端 | 登录失败（`10001`）与 token 失效（`10002`）都是 HTTP 401，仅按状态码清退会把密码错误误判为会话过期 | 清退判断精确匹配业务码 `10002` | `ui/src/data/api/client.ts`、`src/main/java/im/kagami/common/exception/ErrorCode.java` |
| 前端 | 部署到 `kagami.im` + `backend.kagami.im` 后前后端跨域，而 Vite `/api` 代理只在 dev 生效，会掩盖 CORS 问题；若 dev 回退到生产域名，未配地址时会静默打到生产库 | 移除 dev 代理，统一由 `VITE_API_BASE_URL` 指定后端源；未配时 dev 回退 `http://localhost:8080`、生产回退 `https://backend.kagami.im`，后端 CORS 分别放行 `http://localhost:5173` 与 `https://kagami.im` | `ui/src/data/api/client.ts`、`ui/vite.config.ts`、`docker/frontend/Dockerfile` |
| 前端 | `VITE_MEDIA_BASE_URL` 本地音频覆盖让开发与线上的资源来源分叉，且需在本地保留大体积媒体文件 | 歌单统一指向 Cloudflare R2，移除本地覆盖逻辑与本地媒体来源 | `ui/src/stores/playlist.ts`、`ui/public/playlist.json` |
| 工程化 | npm 全局 `omit=dev` 导致 `vue-tsc` 缺失；TS 6 弃用 `baseUrl` 且开启 `erasableSyntaxOnly` | 缺构建工具先查 npm 配置（`--include=dev`）；TS 6 `paths` 写 `./` 相对路径，类字段须显式声明而非构造函数参数属性 | `ui/package.json`、`ui/tsconfig.app.json`、`ui/src/data/api/client.ts` |
| 工程化 | `.dockerignore` 白名单放行 `.env.production.local` 会让镜像产物随构建机未跟踪文件漂移，遗漏 `ui/public/audio` 还会把本地大体积媒体打进镜像 | 统一排除 `**/.env*`，用 Docker `ARG`/`ENV` 显式注入 `VITE_API_BASE_URL`，并排除 `ui/public/audio`、`src/main/resources/keys` | `.dockerignore`、`docker/frontend/Dockerfile` |
| 工程化 | 生产环境变量模板写入明文数据库口令会被提交进版本库 | 模板仅留空值，真实凭据放 gitignored 的 `.env.*.local`，Compose 用 `:?` 缺值即失败 | `../.env.prod.example`、`.gitignore`、`compose.prod.yaml` |

---

## 知识点地图（仓库锚点）

- **后端**：统一信封（`common/web/ResultWrapperAdvice.java`）、异常与分域错误码（`common/exception/`）、审计与时钟（`data/handler/`、`common/time/`）、JWT 与安全链（`security/`）、声明式匿名（`security/config/AnonymousUrlCollector.java`）、限流（`security/ratelimit/`）、用户与通用作者 DTO（`user/`）、文章与分页（`post/`、`data/config/MybatisPlusConfig.java`）、两层评论与测试（`comment/`、`src/test/java/im/kagami/`）。
- **数据库**：`bigserial`、应用侧 `timestamptz`、可空唯一索引（`V2`）、增量回填与排序索引（`V3`）、自引用级联（`V4`）、造数脚本（`docs/mock_data.sql`）。
- **公开站 (`ui/`)**：午后/暮色 OKLCH Token（`ui/src/styles/tokens.css`）、常驻唱片形变与播放控制（`ui/src/components/VinylPlayer.vue`、`ui/src/components/TransportControls.vue`、`ui/public/playlist.json`）、本地 Markdown 可替换数据源（`ui/src/data/`）、路由与滚动恢复（`ui/src/router/index.ts`、`ui/src/views/HomeView.vue`、`ui/src/views/ArticleDetailView.vue`）、Pinia 状态与安全存储（`ui/src/stores/`、`ui/src/utils/storage.ts`）。

---

## 后续演进方向

1. **测试补齐**：补充 `AuthController`、`UserController`、`PostPublicController`、`PostManageController` 的集成测试。
2. **CI 与部署**：GitHub Actions 跑 `mvnw verify` + `ui` 的 `npm run build`；`compose.yaml` 补后端服务编排。
3. **前后端联调**：登录/注册与 `/api` 客户端已打通；继续完善归档/标签/搜索与评论 UI，并将 `src/data/sources/` 切换至后端真实 API。
4. **功能与性能**：PG 全文检索、浏览量/点赞、限流与列表缓存切 Redis。
