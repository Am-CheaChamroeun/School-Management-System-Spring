# Build stage: compiles the jar. Tests run in CI, where Docker is available to them.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q -DskipTests package

# Runtime stage: only a Java runtime and the jar, running without root.
FROM eclipse-temurin:17-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
# Uploaded files; mount a volume here to keep them.
RUN mkdir -p /data/uploads && chown app:app /data/uploads
ENV FILES_DIR=/data/uploads
USER app
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# Healthy once the application, its database and Redis all answer.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
