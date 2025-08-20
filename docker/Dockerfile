# -------- Stage 1: Build --------
FROM eclipse-temurin:21-jdk-jammy AS builder

WORKDIR /app

COPY gradlew build.gradle settings.gradle .
COPY gradle ./gradle
RUN chmod +x gradlew

RUN ./gradlew --no-daemon dependencies || true

COPY . .

RUN ./gradlew clean build --no-daemon -x test

# -------- Stage 2: Runtime --------
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

USER root
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

RUN useradd -m appuser && chown -R appuser:appuser /app
USER appuser

COPY --from=builder --chown=appuser:appuser /app/build/libs/*.jar app.jar

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]

EXPOSE 8080