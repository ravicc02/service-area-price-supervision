FROM node:24-bookworm-slim AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS java
WORKDIR /build/backend
COPY backend/pom.xml ./
COPY backend/src src
COPY --from=web /web/dist ../frontend/dist
RUN mvn -B -ntp -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
ARG REVISION=unknown
LABEL org.opencontainers.image.revision=$REVISION
WORKDIR /app
COPY --from=java /build/backend/target/price-supervision.jar ./app.jar
RUN mkdir -p /app/data/images && chown -R 1001:1001 /app
USER 1001
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx512m", "-jar", "app.jar"]
