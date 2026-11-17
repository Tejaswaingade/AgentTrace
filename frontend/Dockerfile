# =================================================================
# Stage 1: Build Vite React Production Bundle
# =================================================================
FROM node:20-alpine AS builder
WORKDIR /app

# Cache package manifests
COPY package*.json ./
RUN npm ci

# Copy project files and build distribution bundle
COPY . .
RUN npm run build

# =================================================================
# Stage 2: Serve via Lightweight Nginx Alpine
# =================================================================
FROM nginx:alpine AS runner

# Copy custom Nginx proxy and SPA fallback configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy compiled SPA static files from builder
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
