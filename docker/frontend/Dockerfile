FROM node:24-alpine AS builder
WORKDIR /app

COPY ui/package.json ui/package-lock.json ./
RUN npm ci

# Vite inlines VITE_* at build time; env files are excluded by .dockerignore.
ARG VITE_API_BASE_URL
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
ARG VITE_BACKEND_ENABLED=true
ENV VITE_BACKEND_ENABLED=$VITE_BACKEND_ENABLED
COPY ui/ ./
RUN npm run build

FROM nginx:alpine AS production
RUN rm -rf /usr/share/nginx/html/*
COPY --from=builder /app/dist/ /usr/share/nginx/html/
COPY docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
