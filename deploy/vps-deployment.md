# Kagami VPS 部署操作手册

> 版本：1.0  
> 适用项目：Kagami  
> 适用环境：Linux VPS  
> 最后整理：2026-12-30

本文记录 Kagami 从本地 Docker 部署迁移到 VPS 正式部署的操作流程。除了命令本身，也会解释命令的用途、预期结果和常见注意事项。

---

# 一、部署架构

Kagami 使用 Docker 容器运行前端、后端和数据库，VPS 宿主机上的 Nginx 负责 HTTPS 和反向代理。

## 1.1 整体结构

```text
                       Internet
                           |
                           |
                    HTTPS :443
                           |
                           v
                 VPS 宿主机 Nginx
                           |
                +----------+----------+
                |                     |
                v                     v
           kagami.im          backend.kagami.im
                |                     |
                v                     v
         Frontend 容器          Backend 容器
         Nginx + Vue            Spring Boot
                |                     |
                |                     v
                |              PostgreSQL 容器
                |                     |
                |                     v
                |              Docker Volume
                |               持久化数据
                |
                +------ 浏览器 API 请求 ------+
```

## 1.2 各部分职责

| 组件 | 运行位置 | 主要职责 |
|---|---|---|
| Nginx | VPS 宿主机 | HTTPS、域名转发、反向代理 |
| Frontend | Docker | 提供 Vue 构建后的静态文件 |
| Backend | Docker | Spring Boot API 服务 |
| PostgreSQL | Docker | 持久化保存业务数据 |
| Docker Volume | Docker | 保存数据库数据 |
| GHCR | GitHub | 存储前后端 Docker 镜像 |

## 1.3 生产环境域名

- 前端：`https://kagami.im`
- 后端：`https://backend.kagami.im`

前端和后端使用独立域名，前端通过 HTTPS 请求后端 API。

## 1.4 Docker 镜像

前端：

```text
ghcr.io/kagami-im/kagami-frontend:latest
```

后端：

```text
ghcr.io/kagami-im/kagami-backend:latest
```

数据库：

```text
postgres:18.4
```

前后端镜像由 GitHub Actions 自动构建并推送到 GitHub Container Registry（GHCR）。

VPS 只负责拉取已经构建好的镜像，不负责重新构建前后端。

---

# 二、部署前的准备

正式部署前，需要准备以下内容：

- 一台可以正常访问互联网的 Linux VPS。
- 已配置好的域名 DNS。
- VPS 已安装 Docker Engine。
- VPS 已安装 Docker Compose 插件。
- 已安装 Nginx。
- 已发布到 GHCR 的前后端镜像。
- GitHub Personal Access Token，具有 `read:packages` 权限。
- 用于生产环境的 JWT RSA 密钥对。

**重要：生产环境的数据库密码、JWT 私钥和环境变量文件不能提交到 GitHub，也不能放进 Docker 镜像。**

---

# 三、检查 VPS 环境

以下命令均在 VPS 的 SSH 终端中执行。

## 3.1 检查系统信息

```bash
uname -a
```

查看 Linux 内核和系统架构信息。

```bash
uname -m
```

查看 CPU 架构。常见的 x86_64 可以使用目前发布的 Linux AMD64 镜像。

## 3.2 检查 Docker

```bash
docker --version
```

查看 Docker 是否已经安装。

```bash
docker compose version
```

查看 Docker Compose 插件是否可用。

```bash
docker info
```

查看 Docker Engine 的运行状态、存储驱动、镜像架构等信息。

如果这些命令无法正常执行，需要先完成 Docker 环境安装。

## 3.3 检查 Nginx

```bash
nginx -v
```

查看 Nginx 版本。

```bash
sudo systemctl status nginx
```

检查 Nginx 服务状态。

如果服务没有启动：

```bash
sudo systemctl enable --now nginx
```

其中：

- `enable`：设置系统启动时自动启动 Nginx。
- `--now`：立即启动 Nginx。

---

# 四、创建 VPS 部署目录

建议将 Kagami 的部署配置、环境变量和密钥统一放在 `/opt/kagami` 下。

```bash
sudo mkdir -p /opt/kagami/keys
```

创建部署目录和密钥目录。

```bash
sudo chown -R "$USER":"$(id -gn)" /opt/kagami
```

将目录所有权交给当前 SSH 用户，方便后续编辑文件。

```bash
cd /opt/kagami
```

进入部署目录。

```bash
pwd
```

确认当前目录：

```text
/opt/kagami
```

建议最终目录结构如下：

```text
/opt/kagami/
├── compose.prod.yaml
├── .env.prod
├── .env.prod.local
└── keys/
    ├── private_key.pem
    └── public_key.pem
```

其中：

- `compose.prod.yaml`：生产环境 Docker Compose 配置。
- `.env.prod`：项目提供的环境变量模板。
- `.env.prod.local`：真正使用的生产环境变量。
- `keys/`：生产环境 JWT 密钥。

`.env.prod.local` 和 `keys/private_key.pem` 不应该提交到 Git。

---

# 五、准备生产环境 JWT 密钥

生产环境必须使用独立的 JWT RSA 密钥对。

不要直接复制本地开发环境的私钥，也不要使用 CI 测试时生成的临时密钥。

## 5.1 生成私钥

```bash
cd /opt/kagami

umask 077

openssl genpkey -algorithm RSA \
  -pkeyopt rsa_keygen_bits:2048 \
  -out keys/private_key.pem
```

作用：

- `openssl genpkey`：生成私钥。
- `-algorithm RSA`：使用 RSA 算法。
- `rsa_keygen_bits:2048`：生成 2048 位 RSA 密钥。
- `-out`：指定输出文件。
- `umask 077`：限制新建文件的默认权限，避免其他用户读取密钥。

## 5.2 从私钥导出公钥

```bash
openssl pkey \
  -in keys/private_key.pem \
  -pubout \
  -out keys/public_key.pem
```

这里不需要另外生成一把密钥。

公钥是从刚才生成的私钥中导出的，二者属于同一组密钥对。

## 5.3 设置文件权限

```bash
chmod 600 keys/private_key.pem
chmod 644 keys/public_key.pem
```

含义：

- `600`：只有文件所有者可以读取和修改私钥。
- `644`：所有用户可以读取公钥，但只有所有者可以修改。

检查文件是否存在：

```bash
ls -l keys/
```

应该看到两个 PEM 文件。

**不要使用 `cat` 查看私钥内容，也不要将私钥发给他人。**

---

# 六、配置生产环境变量

## 6.1 准备环境变量模板

将 GitHub 仓库中的 `.env.prod` 模板放入 `/opt/kagami`。

可以使用 Git 下载仓库文件，也可以通过其他安全方式复制。

注意：如果仓库是私有的，不能直接假设 VPS 可以匿名下载。

## 6.2 创建真实环境变量文件

```bash
cp .env.prod .env.prod.local
```

复制模板，创建实际使用的配置文件。

`.env.prod` 保留为模板，`.env.prod.local` 保存生产环境真实配置。

编辑：

```bash
nano .env.prod.local
```

根据项目当前的 `.env.prod` 模板填写：

```dotenv
POSTGRES_DB=kagami
POSTGRES_USER=kagami
POSTGRES_PASSWORD=替换成强随机密码

JWT_PRIVATE_KEY_FILE=/opt/kagami/keys/private_key.pem
JWT_PUBLIC_KEY_FILE=/opt/kagami/keys/public_key.pem
```

其中：

- `POSTGRES_DB`：数据库名称。
- `POSTGRES_USER`：数据库用户名。
- `POSTGRES_PASSWORD`：数据库密码。
- `JWT_PRIVATE_KEY_FILE`：宿主机上的 JWT 私钥路径。
- `JWT_PUBLIC_KEY_FILE`：宿主机上的 JWT 公钥路径。

数据库密码可以通过以下命令生成：

```bash
openssl rand -hex 32
```

该命令会生成随机十六进制字符串，适合作为数据库密码。

将生成的密码填入 `.env.prod.local`。

设置环境变量文件权限：

```bash
chmod 600 .env.prod.local
```

只有当前文件所有者可以读取和修改它。

**注意：不要把真实密码粘贴到聊天记录、GitHub Issue 或公开日志中。**

---

# 七、登录 GHCR 并拉取镜像

Kagami 的前后端镜像保存在 GitHub Container Registry。

VPS 需要先登录 GHCR，才可以拉取私有镜像。

## 7.1 创建 GitHub Token

在 GitHub 中创建 Personal Access Token (classic)。

只需要授予：

```text
read:packages
```

该权限允许 VPS 下载镜像，不需要授予仓库写入权限。

Token 创建后请妥善保管。

## 7.2 登录 GHCR

在 VPS 执行：

```bash
read -s GHCR_TOKEN
```

输入 Token。

`-s` 表示静默输入，输入内容不会显示在终端上。

然后执行：

```bash
echo "$GHCR_TOKEN" | docker login ghcr.io \
  -u 你的GitHub用户名 \
  --password-stdin
```

作用：

- `docker login`：登录 Docker 镜像仓库。
- `ghcr.io`：GitHub Container Registry。
- `-u`：GitHub 用户名。
- `--password-stdin`：从标准输入读取 Token，避免将 Token 直接写入命令参数。

成功时应该看到：

```text
Login Succeeded
```

清除当前 shell 中的 Token 变量：

```bash
unset GHCR_TOKEN
```

## 7.3 拉取镜像

```bash
docker pull ghcr.io/kagami-im/kagami-frontend:latest
```

拉取前端镜像。

```bash
docker pull ghcr.io/kagami-im/kagami-backend:latest
```

拉取后端镜像。

检查镜像：

```bash
docker images | grep kagami
```

应该能看到前后端镜像。

注意：`latest` 表示当前发布的最新版本，不代表 VPS 自动更新。每次发布新版本后，需要重新执行拉取和容器更新流程。

---

# 八、部署前检查 Compose 配置

确保 `/opt/kagami` 中存在：

```text
compose.prod.yaml
.env.prod.local
keys/private_key.pem
keys/public_key.pem
```

可以执行：

```bash
ls -la
ls -la keys/
```

检查文件是否存在。

然后验证 Compose 配置：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  config -q
```

这条命令的作用：

- `docker compose`：调用 Compose。
- `--env-file`：指定环境变量文件。
- `-f`：指定 Compose 配置文件。
- `config`：解析并检查 Compose 配置。
- `-q`：静默模式，只在发生错误时输出信息。

如果没有任何错误输出，说明 Compose 文件可以正常解析。

如果报错，不要继续启动容器，先检查错误信息。

---

# 九、启动 Kagami

**执行本节前，请再次确认：**

1. GHCR 前后端镜像已成功拉取。
2. `.env.prod.local` 已填写正确。
3. JWT 密钥文件存在。
4. `compose.prod.yaml` 配置检查通过。
5. VPS 的 80、443 端口已按计划开放。

## 9.1 拉取最新镜像

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  pull
```

根据 Compose 文件中的 `image` 配置，从 GHCR 和 Docker Hub 拉取所需镜像。

## 9.2 启动容器

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  up -d
```

作用：

- `up`：创建并启动服务。
- `-d`：后台运行，不占用当前终端。

Compose 会根据配置创建前端、后端和数据库容器。

首次启动时，PostgreSQL 可能需要初始化数据库，Spring Boot 也可能执行 Flyway 数据库迁移。

## 9.3 查看容器状态

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps
```

查看当前 Compose 项目中所有容器的状态。

重点检查：

- 前端容器是否正常运行。
- 后端容器是否正常运行。
- PostgreSQL 是否显示 healthy（如果配置了健康检查）。

## 9.4 查看后端日志

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=100 backend
```

查看后端最近 100 行日志。

持续跟踪日志：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs -f backend
```

按 `Ctrl + C` 可以退出日志跟踪，不会停止容器。

正常启动时，应关注：

- Spring Boot 启动成功。
- PostgreSQL 连接成功。
- Flyway migration 成功。
- Tomcat 正常启动。
- 没有持续出现异常堆栈。

## 9.5 查看数据库日志

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=100 postgres
```

查看 PostgreSQL 最近的日志。

---

# 十、配置宿主机 Nginx

Nginx 安装在 VPS 宿主机上，不放进前端或后端容器。

它负责：

1. 接收浏览器 HTTPS 请求。
2. 根据域名判断请求目标。
3. 将前端请求转发给前端容器。
4. 将后端 API 请求转发给后端容器。

## 10.1 确认 Docker 端口映射

先查看：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps
```

确认 `compose.prod.yaml` 中前端和后端的宿主机端口映射。

下面的 Nginx 示例假设：

- 前端容器映射到宿主机 `127.0.0.1:8081`。
- 后端容器映射到宿主机 `127.0.0.1:8080`。

**如果生产 Compose 中使用了其他端口，请以实际配置为准，不要直接照抄端口。**

## 10.2 前端 Nginx 配置示例

创建站点配置：

```bash
sudo nano /etc/nginx/conf.d/kagami.conf
```

前端域名配置示例：

```nginx
server {
    listen 80;
    server_name kagami.im www.kagami.im;

    location / {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

## 10.3 后端 Nginx 配置示例

同一个配置文件中可以增加：

```nginx
server {
    listen 80;
    server_name backend.kagami.im;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

说明：

- `server_name`：指定该配置负责的域名。
- `location /`：匹配所有路径。
- `proxy_pass`：将请求转发给指定的服务。
- `proxy_set_header`：把客户端请求信息传递给后端服务。

如果项目实际配置了 WebSocket 或其他特殊请求，还需要根据项目需求补充对应配置。

## 10.4 检查 Nginx 配置

```bash
sudo nginx -t
```

检查配置文件语法。

成功时应该看到类似：

```text
syntax is ok
test is successful
```

只有检查成功后才执行重载：

```bash
sudo systemctl reload nginx
```

`reload` 会让 Nginx 重新加载配置，通常不需要完全停止服务。

---

# 十一、配置 HTTPS

正式环境不应该长期使用 HTTP。

可以使用 Let's Encrypt 为两个域名签发证书。

证书需要覆盖：

```text
kagami.im
www.kagami.im
backend.kagami.im
```

具体可以使用 Certbot 的 Nginx 插件，或者按照 VPS 系统对应的 Certbot 安装方式配置。

签发证书后，检查：

```bash
sudo nginx -t
```

然后：

```bash
sudo systemctl reload nginx
```

确认 HTTP 到 HTTPS 的跳转和证书配置正常。

还需要确认：

- DNS 已指向 VPS。
- VPS 防火墙允许 TCP 80 和 443。
- 证书自动续期已经配置。
- HTTPS 下前端能够正常请求 `https://backend.kagami.im`。

---

# 十二、正式验证

部署完成后，建议按照以下顺序检查。

## 12.1 检查容器

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps
```

检查三个服务是否正常运行。

## 12.2 检查前端域名

```bash
curl -I https://kagami.im
```

查看 HTTP 响应头。

如果返回正常的 HTTP 状态码，说明请求已经到达 Web 服务。

## 12.3 检查后端域名

```bash
curl -I https://backend.kagami.im
```

注意：后端根路径 `/` 返回 404 不一定意味着服务故障。应结合项目真实 API 路由或健康检查接口判断。

## 12.4 浏览器验证

打开：

```text
https://kagami.im
```

重点测试：

1. 页面是否能够正常打开。
2. 静态资源是否加载成功。
3. 登录是否正常。
4. API 请求是否成功。
5. 数据库读写是否正常。
6. 页面刷新后路由是否正常。
7. 浏览器控制台是否出现 CORS 错误。

如果页面能够打开，但登录或数据加载失败，优先检查浏览器 Network 中的 API 请求和后端日志。

---

# 十三、以后如何更新 Kagami

正常情况下，不需要每次都重新安装 Docker、配置密钥或初始化数据库。

未来更新流程会简单很多。

## 13.1 在本地提交代码

完成开发后，将代码提交并推送到 GitHub 的 `master` 分支。

GitHub Actions 会自动：

1. 安装前端依赖。
2. 构建前端。
3. 执行后端测试。
4. 构建前端 Docker 镜像。
5. 构建后端 Docker 镜像。
6. 推送镜像到 GHCR。

只有 CI 成功后，才会发布镜像。

发布标签包括：

```text
latest
sha-完整commit哈希
```

## 13.2 在 VPS 拉取新镜像

进入部署目录：

```bash
cd /opt/kagami
```

拉取最新镜像：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  pull
```

## 13.3 更新容器

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  up -d
```

Compose 会根据镜像变化更新需要更新的容器。

PostgreSQL 数据保存在 Docker Volume 中，不会因为更新前后端镜像而自动删除。

## 13.4 检查更新结果

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps
```

查看后端日志：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=100 backend
```

如果没有问题，更新就完成了。

---

# 十四、数据库备份与恢复

数据库数据是最重要的生产数据之一。

**不要把 Docker Volume 当成备份。**

Volume 只负责持久化，不等于有独立备份。

## 14.1 创建备份目录

```bash
sudo mkdir -p /opt/kagami/backups
sudo chown -R "$USER":"$(id -gn)" /opt/kagami/backups
```

## 14.2 备份数据库

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  exec -T postgres \
  sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' \
  > "/opt/kagami/backups/kagami-$(date +%F-%H%M%S).dump"
```

说明：

- `exec`：在运行中的数据库容器内执行命令。
- `-T`：不分配伪终端，适合将输出重定向到文件。
- `pg_dump`：导出 PostgreSQL 数据库。
- `-Fc`：使用 PostgreSQL 自定义归档格式。
- `date`：将当前日期和时间写入备份文件名。

检查备份文件：

```bash
ls -lh /opt/kagami/backups/
```

建议定期将备份复制到 VPS 以外的安全存储位置。

## 14.3 恢复数据库

恢复前，先确认备份文件正确，并做好当前数据库的额外备份。

下面是恢复到现有数据库的示例：

```bash
cat /opt/kagami/backups/备份文件.dump | \
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  exec -T postgres \
  sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists'
```

注意：

- `--clean` 会在恢复时清理归档中对应的已有对象。
- 恢复操作可能覆盖或删除现有数据库对象。
- 正式恢复前必须确认目标数据库和备份文件。
- 不要在没有备份的情况下尝试恢复。

---

# 十五、常用维护命令

以下命令在 `/opt/kagami` 目录中执行。

为了方便，可以先设置 shell 别名：

```bash
alias kc='docker compose --env-file /opt/kagami/.env.prod.local -f /opt/kagami/compose.prod.yaml'
```

设置后可以直接使用：

```bash
kc ps
kc logs --tail=100 backend
kc logs --tail=100 frontend
kc pull
kc up -d
```

注意：别名只在当前 shell 会话中有效。如果希望长期使用，可以将其写入自己的 shell 配置文件。

## 15.1 查看容器

```bash
docker ps
```

查看所有正在运行的容器。

```bash
docker ps -a
```

查看所有容器，包括已经退出的容器。

## 15.2 查看资源占用

```bash
docker stats
```

实时查看容器的 CPU、内存和网络使用情况。

## 15.3 查看磁盘空间

```bash
df -h
```

查看 VPS 磁盘使用情况。

```bash
docker system df
```

查看 Docker 镜像、容器、Volume 等资源占用。

## 15.4 重启服务

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  restart backend
```

只重启后端。

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  restart frontend
```

只重启前端。

## 15.5 停止服务

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  stop
```

停止 Compose 管理的容器，但保留容器和数据。

## 15.6 启动服务

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  start
```

重新启动已经停止的容器。

---

# 十六、常见故障排查

## 16.1 后端无法连接数据库

查看后端日志：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=200 backend
```

查看数据库日志：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=200 postgres
```

重点检查：

- PostgreSQL 是否启动。
- 数据库健康检查是否通过。
- 数据库用户名和密码是否一致。
- 数据库名称是否正确。
- Compose 中后端是否使用正确的数据库服务名称。

## 16.2 后端启动失败

检查：

- JWT 私钥和公钥是否存在。
- 容器内密钥挂载路径是否正确。
- 私钥文件权限是否允许容器读取。
- 环境变量是否正确传入。
- 数据库是否可用。

不要直接通过删除容器或数据库 Volume 来尝试解决问题。

## 16.3 前端能够打开，但 API 请求失败

优先检查：

1. 浏览器开发者工具 Network。
2. API 请求地址是否为 `https://backend.kagami.im`。
3. 后端容器是否正常运行。
4. 宿主机 Nginx 是否正确转发。
5. 后端 CORS 是否允许 `https://kagami.im`。
6. 后端日志中是否出现请求异常。

## 16.4 Nginx 返回 502

502 通常表示 Nginx 无法连接上游服务。

检查：

```bash
sudo nginx -t
```

然后：

```bash
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps
```

确认前端和后端容器正常运行，并核对 Nginx 的 `proxy_pass` 地址与 Compose 端口映射是否一致。

## 16.5 GHCR 拉取镜像失败

重新检查登录状态：

```bash
docker login ghcr.io
```

然后检查：

- Token 是否过期。
- Token 是否具有 `read:packages` 权限。
- 镜像名称是否正确。
- 当前 GitHub 账号是否有权限访问对应 Package。

## 16.6 数据库 Volume

查看 Volume：

```bash
docker volume ls
```

检查 Compose 创建的数据库 Volume。

**特别警告：不要随意执行以下命令：**

```bash
docker compose down -v
```

`-v` 会删除 Compose 管理的命名 Volume，可能导致 PostgreSQL 数据丢失。

普通停止或更新不需要使用 `-v`。

---

# 十七、生产环境安全注意事项

1. 不要将 `.env.prod.local` 提交到 Git。
2. 不要将 JWT 私钥提交到 Git。
3. 不要把数据库密码写进 Dockerfile。
4. 不要将 GHCR Token 写入脚本或公开日志。
5. 数据库不应直接暴露到公网。
6. 前后端 Docker 端口建议只绑定 `127.0.0.1`，由宿主机 Nginx 转发。
7. SSH、HTTP、HTTPS 端口按实际需求开放。
8. 定期备份 PostgreSQL。
9. 定期检查 VPS 磁盘空间。
10. 生产数据库迁移前，先做好数据库备份。
11. 不要在没有备份的情况下删除数据库 Volume。
12. 保留生产环境独立的 JWT 密钥，不要和开发、测试环境共用。

---

# 十八、完整部署流程速查

以下是首次部署时的主要操作顺序：

```bash
# 1. 创建部署目录
sudo mkdir -p /opt/kagami/keys
sudo chown -R "$USER":"$(id -gn)" /opt/kagami
cd /opt/kagami

# 2. 生成生产环境 JWT 密钥
umask 077

openssl genpkey -algorithm RSA \
  -pkeyopt rsa_keygen_bits:2048 \
  -out keys/private_key.pem

openssl pkey \
  -in keys/private_key.pem \
  -pubout \
  -out keys/public_key.pem

chmod 600 keys/private_key.pem
chmod 644 keys/public_key.pem

# 3. 准备环境变量
cp .env.prod .env.prod.local
nano .env.prod.local
chmod 600 .env.prod.local

# 4. 登录 GHCR
read -s GHCR_TOKEN
echo "$GHCR_TOKEN" | docker login ghcr.io \
  -u 你的GitHub用户名 \
  --password-stdin
unset GHCR_TOKEN

# 5. 检查 Compose 配置
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  config -q

# 6. 拉取镜像
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  pull

# 7. 启动服务
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  up -d

# 8. 检查容器状态
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  ps

# 9. 查看后端日志
docker compose \
  --env-file .env.prod.local \
  -f compose.prod.yaml \
  logs --tail=100 backend

# 10. 检查宿主机 Nginx
sudo nginx -t
sudo systemctl reload nginx
```

首次部署与日常更新不同：首次部署还需要准备 DNS、HTTPS、Nginx、密钥和环境变量；日常更新通常只需要拉取新镜像并执行 `up -d`。

---

# 十九、部署原则总结

Kagami 的生产部署遵循以下原则：

- GitHub Actions 负责自动测试和构建镜像。
- GHCR 负责保存已经构建好的镜像。
- VPS 负责拉取镜像和运行容器。
- 宿主机 Nginx 负责 HTTPS 和反向代理。
- PostgreSQL 使用 Docker Volume 持久化数据。
- JWT 密钥和生产环境变量只保存在 VPS。
- 更新前后端不应该影响数据库数据。
- 数据库备份与恢复需要独立管理。

这套方案将开发、构建、发布和运行分开，未来 Kagami 的前端、后端可以独立更新，而不需要每次都在 VPS 上重新编译项目。

**重要：本文中的端口映射、Nginx 上游地址以及 Compose 服务名称，需要以仓库当前 `compose.prod.yaml` 的实际内容为最终依据。正式执行前先核对，不要将示例配置未经检查直接用于生产环境。**
