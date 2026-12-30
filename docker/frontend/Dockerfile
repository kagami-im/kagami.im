FROM node:24-alpine AS builder
WORKDIR /app

COPY ui/package.json ui/package-lock.json ./
RUN npm ci

# ui/.env.production must stay in the build context for VITE_API_BASE_URL.
COPY ui/ ./
RUN npm run build

FROM nginx:alpine AS production
RUN rm -rf /usr/share/nginx/html/*
COPY --from=builder /app/dist/ /usr/share/nginx/html/
COPY docker/frontend/nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
