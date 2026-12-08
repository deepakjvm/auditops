# =============================================================================
# Stage 1: Build the Spring Boot Application
# =============================================================================
ARG BUILDER_IMAGE=maven:3-eclipse-temurin-25-alpine
ARG RUNTIME_IMAGE=eclipse-temurin:25-jre-alpine

FROM --platform=$BUILDPLATFORM ${BUILDER_IMAGE} AS builder

WORKDIR /build

# Copy pom.xml first to take advantage of Docker layer caching
COPY pom.xml .

# Download dependencies offline (cache layer)
RUN mvn dependency:go-offline -B || true

# Copy source code
COPY src ./src

# Package production WAR (executable archive with embedded Tomcat)
RUN mvn clean package -DskipTests

# =============================================================================
# Stage 2: Production Runtime Container (AWS ECS Ready)
# =============================================================================
FROM ${RUNTIME_IMAGE} AS runtime

# Install tzdata and utilities for container health checks
RUN apk add --no-cache tzdata curl wget

# Create a non-privileged user and group for container security (ECS Best Practice)
RUN addgroup -g 10001 -S appgroup && \
    adduser -u 10001 -S appuser -G appgroup

WORKDIR /app

# Copy the built executable WAR from the builder stage
COPY --from=builder --chown=appuser:appgroup /build/target/*.war /app/app.war

# Set default environment variables for ECS / Containerized Java
ENV SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

# Expose standard container port
EXPOSE 8080

# Switch to non-root user
USER 10001:10001

# ECS / Docker Healthcheck using Spring Boot Actuator Liveness Probe
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:${SERVER_PORT}/actuator/health/liveness || exit 1

# Execute Spring Boot application directly (exec ensures proper SIGTERM propagation for graceful shutdown)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -jar /app/app.war"]
