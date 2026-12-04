# Build stage: compile and package the Spring Boot jar
FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace

# download dependencies first so code changes reuse this layer
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -q package -DskipTests && cp target/reserve-backend-*.jar app.jar

# Runtime stage: a small JRE image that runs as a non-root user
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S reserve && adduser -S reserve -G reserve \
    && mkdir -p /app/uploads \
    && chown -R reserve:reserve /app
USER reserve

COPY --from=build --chown=reserve:reserve /workspace/app.jar app.jar

ENV TRAVELER_MEDIA_STORAGE_DIR=/app/uploads/traveler-media \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC"

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
