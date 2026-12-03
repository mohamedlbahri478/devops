# syntax=docker/dockerfile:1
# ============================================================
# Frontend Angular 22 (builder @angular/build:application)
# Build : npm run build (= ng build, configuration production)
# Sortie : dist/frontend/browser
# Contexte de build : dossier frontend/ (celui qui contient package.json)
# ============================================================

# ---------- Étape 1 : build Angular ----------
FROM node:24-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .

# Les services Angular appellent l'API en dur sur http://localhost:8080
# (src/app/services/*.service.ts). Le navigateur de l'utilisateur appelle l'API
# directement : on peut donc réécrire l'URL au build (sans toucher au dépôt).
ARG API_URL=http://localhost:8080
RUN sed -i "s#http://localhost:8080#${API_URL}#g" src/app/services/*.ts

RUN npm run build -- --configuration production

# ---------- Étape 2 : nginx qui sert les fichiers statiques ----------
FROM nginx:alpine
RUN rm -f /etc/nginx/conf.d/default.conf
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
