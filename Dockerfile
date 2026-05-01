# ── Stage 1: Build React frontend ────────────────────────────────────
FROM node:20-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package.json .
RUN npm install
COPY frontend/ .
RUN npm run build

# ── Stage 2: Build Spring Boot backend ───────────────────────────────
FROM maven:3.9-eclipse-temurin-17 AS backend-build
WORKDIR /app/backend
COPY backend/pom.xml .
RUN mvn dependency:go-offline -q
COPY backend/src ./src
RUN mvn package -DskipTests -q

# ── Stage 3: Final runtime image ─────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Copy Spring Boot jar
COPY --from=backend-build /app/backend/target/*.jar app.jar

# Copy compiled React app — Spring Boot serves it at /
COPY --from=frontend-build /app/frontend/dist /app/static

EXPOSE 8080

# Use shell form (not exec form) so ${PORT} is expanded by the shell
CMD java \
  -Dserver.port=${PORT:-8080} \
  -Dspring.web.resources.static-locations=file:/app/static/ \
  -jar app.jar
