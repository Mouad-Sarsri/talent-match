# =========================================================
# Backend — build multi-stage (Maven Wrapper, puis image d'exécution légère)
# Version de Java alignée sur <java.version> du pom.xml
# =========================================================

# --- Étape 1 : build ---
FROM eclipse-temurin:26-jdk-alpine AS build
WORKDIR /app

# Le cache Maven (~/.m2) est un cache BuildKit persistant : les dépendances téléchargées sont
# conservées entre les builds, même si un build échoue (réseau coupé, timeout). Il suffit alors de
# relancer : seul ce qui manque est retéléchargé.
ENV MAVEN_OPTS="-Dmaven.wagon.http.retryHandler.count=5 -Dmaven.wagon.http.pool=false -Daether.connector.http.connectionMaxTtl=25"

COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 chmod +x mvnw && ./mvnw -B -q clean package -DskipTests

# --- Étape 2 : exécution ---
FROM eclipse-temurin:26-jre-alpine
WORKDIR /app

# Utilisateur non-root ; le dossier d'upload doit exister AVANT le changement d'utilisateur et lui appartenir
RUN addgroup -S spring && adduser -S spring -G spring \
    && mkdir -p /data/uploads && chown -R spring:spring /data/uploads
USER spring:spring

COPY --from=build /app/target/*.jar app.jar
VOLUME ["/data/uploads"]
EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=10 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
