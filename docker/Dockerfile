# -------- Stage 1: Build --------
FROM eclipse-temurin:21-jdk-jammy AS builder

WORKDIR /app

# Копіюємо тільки файли Gradle для кешування залежностей
COPY gradlew build.gradle settings.gradle ./
COPY gradle ./gradle

# Качаємо залежності (кешуємо)
RUN ./gradlew dependencies --no-daemon || return 0

# Копіюємо решту коду
COPY . .

# Збираємо jar, пропускаючи тести для продакшену
RUN ./gradlew clean build --no-daemon -x test

# -------- Stage 2: Runtime --------
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Створюємо користувача без root-прав
RUN useradd -m appuser
# Змінюємо власника робочої директорії
RUN chown -R appuser:appuser /app
USER appuser

# Копіюємо jar, використовуючи шаблон для універсальності
COPY --from=builder --chown=appuser:appuser /app/build/libs/*.jar app.jar

# Додаємо HEALTHCHECK для перевірки стану додатку
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD curl -f http://localhost:8080/actuator/health || exit 1

# JVM flags для контейнерів
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:+ExitOnOutOfMemoryError", \
    "-Xms256m", "-Xmx512m", \
    "-jar", "/app.jar"]