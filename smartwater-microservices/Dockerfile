# syntax=docker/dockerfile:1.7

# ==================== Stage 1: Maven Multi-Module Builder ====================
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

ARG SERVICE_NAME

COPY pom.xml .
COPY common-lib common-lib
COPY discovery-server discovery-server
COPY config-server config-server
COPY api-gateway api-gateway
COPY auth-service auth-service
COPY user-service user-service
COPY infrastructure-service infrastructure-service
COPY meter-data-service meter-data-service
COPY billing-service billing-service
COPY alert-service alert-service
COPY notification-service notification-service
COPY support-service support-service

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B clean package -pl "${SERVICE_NAME}" -am -DskipTests && \
    find "${SERVICE_NAME}/target" -maxdepth 1 -name "*.jar" ! -name "*-sources.jar" ! -name "*-javadoc.jar" -exec cp {} /workspace/app.jar \;

# ==================== Stage 2: Hardened Minimal Runtime ====================
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN apk add --no-cache curl && \
    addgroup -S smartwater && \
    adduser -S smartwater -G smartwater

WORKDIR /app

# Persistent directory for generated billing PDFs (owned by non-root user)
RUN mkdir -p /app/invoices && chown -R smartwater:smartwater /app

COPY --from=builder --chown=smartwater:smartwater /workspace/app.jar /app/app.jar

USER smartwater

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]