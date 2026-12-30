# ============================================================
# Stage 1：构建前端项目
# 使用 Node.js 安装依赖，并将 Vue + TypeScript 项目编译为静态文件
# ============================================================

FROM node:24-alpine AS builder

# 设置容器内的工作目录
WORKDIR /app

# 先复制依赖清单
# 单独复制这两个文件，可以充分利用 Docker 构建缓存
COPY ui/package.json ui/package-lock.json ./

# 根据 package-lock.json 安装依赖
# npm ci 比 npm install 更适合自动化构建
RUN npm ci

# 复制前端项目的其余源代码
COPY ui/ ./

# 执行前端生产构建
# 对应 package.json 中的 npm run build
RUN npm run build


# ============================================================
# Stage 2：运行前端项目
# 使用 Nginx 托管构建完成的静态文件
# ============================================================

FROM nginx:alpine AS production

# 删除 Nginx 默认欢迎页面
RUN rm -rf /usr/share/nginx/html/*

# 将第一阶段生成的 dist 文件复制到 Nginx 静态资源目录
COPY --from=builder /app/dist/ /usr/share/nginx/html/

# 使用我们自己的 Nginx 配置
COPY docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf

# 容器对外提供 HTTP 服务
EXPOSE 80

# 前台运行 Nginx，避免容器因主进程退出而停止
CMD ["nginx", "-g", "daemon off;"]