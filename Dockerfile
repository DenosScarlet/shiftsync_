# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# 1. Сборка фронтенда (Vite + React)
# ---------------------------------------------------------------------------
FROM node:24-alpine AS frontend

WORKDIR /frontend

# Сначала только манифесты — слой с зависимостями кэшируется между сборками.
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./

# outDir переопределяем, чтобы сборка не писала в ../src/main/resources/static
# внутри контейнера: результат заберём из этого stage.
RUN npx vite build --outDir dist


# ---------------------------------------------------------------------------
# 2. Сборка Spring Boot приложения (Java 25)
# ---------------------------------------------------------------------------
FROM maven:3.10-eclipse-temurin-25 AS backend

WORKDIR /build

COPY pom.xml ./
RUN mvn -B -DskipTests dependency:go-offline

COPY src ./src

# Готовая статика попадает в classpath приложения.
COPY --from=frontend /frontend/dist ./src/main/resources/static

# Тесты не запускаем и не компилируем: они требуют Docker/Testcontainers.
RUN mvn -B -Dmaven.test.skip=true package


# ---------------------------------------------------------------------------
# 3. Runtime
# ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jre-noble

WORKDIR /app

RUN groupadd --system app \
    && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app

COPY --from=backend /build/target/*.jar /app/app.jar
RUN chown -R app:app /app

USER app

# Render передаёт свой порт через PORT (см. server.port в application.yaml).
EXPOSE 8080

# 65% от лимита памяти контейнера (на free-плане Render это 512 МБ):
# остальное уходит на metaspace, code cache и стеки потоков.
# SerialGC дешевле для 0.1 CPU, ExitOnOutOfMemoryError перезапускает контейнер вместо зависания.
# TieredStopAtLevel=1 (только C1) заметно ускоряет старт JVM на слабом CPU:
# для free-плана Render важнее время запуска, чем пиковая производительность.
# PerfDisableSharedMem убирает запись hsperfdata в /tmp.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+PerfDisableSharedMem -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
