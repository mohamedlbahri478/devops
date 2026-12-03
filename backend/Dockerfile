# syntax=docker/dockerfile:1
# ============================================================
# Backend Spring Boot (Java 17, Maven) - groupId tn.esprit
# artifact backend, version 1.0.0  ->  target/backend-1.0.0.jar
# Contexte de build : dossier backend/ (celui qui contient pom.xml)
# ============================================================

# ---------- Étape 1 : build Maven ----------
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /build

# On copie d'abord le pom.xml pour profiter du cache Docker des dépendances
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Les tests d'intégration nécessitent MySQL : on les saute dans l'image
RUN mvn -B -q clean package -DskipTests

# ---------- Étape 2 : runtime léger (JRE seulement) ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Utilisateur non-root
RUN addgroup -S spring && adduser -S spring -G spring
USER spring

# Nom réel du jar : <artifactId>-<version>.jar = backend-1.0.0.jar
COPY --from=build /build/target/backend-1.0.0.jar app.jar

# server.port n'est pas défini dans application.properties -> port par défaut de Spring Boot
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
