# =========================================================
# Frontend : Angular + Bootstrap 5
# Build multi-stage : compilation Angular, puis service statique via Nginx
# =========================================================

# --- Étape 1 : build ---
# Debian (glibc) et non Alpine (musl) : les binaires natifs de l'outil de build Angular n'y sont pas tous fournis
FROM node:22-slim AS build
WORKDIR /app

# Manifestes d'abord : le cache Docker évite de réinstaller tant que package*.json ne change pas
COPY package.json package-lock.json ./
RUN npm ci

# Ces valeurs sont figées dans les fichiers statiques au build (scripts/set-env.mjs les écrit dans
# src/environments/environment.ts). Elles doivent être joignables depuis le NAVIGATEUR de l'utilisateur.
ARG API_BASE_URL=http://localhost:8080/api
ARG KEYCLOAK_URL=http://localhost:8081
ARG KEYCLOAK_REALM=talent-match
ARG KEYCLOAK_CLIENT_ID=talent-match-frontend
ENV API_BASE_URL=${API_BASE_URL} \
    KEYCLOAK_URL=${KEYCLOAK_URL} \
    KEYCLOAK_REALM=${KEYCLOAK_REALM} \
    KEYCLOAK_CLIENT_ID=${KEYCLOAK_CLIENT_ID}

COPY . .
RUN npm run build -- --configuration=production

# --- Étape 2 : service statique ---
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/talent-match-frontend/browser /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
