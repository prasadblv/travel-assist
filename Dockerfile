# Walking skeleton image (unit u1-walking-skeleton, infrastructure design).
# Stage 1 builds the jar with the Maven wrapper; stage 2 is the Java 21 runtime, non-root.
# Tests run in CI (.github/workflows/ci.yml) and are not repeated here.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY mvnw pom.xml checkstyle.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre AS runtime
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/target/travel-assistant-1.0.0.jar /app/app.jar

# Numeric user: the chart sets runAsUser 1000 and runAsNonRoot, so no account has to exist in the image.
USER 1000:1000

# Management port (health probes) is not routed by the ingress; see the chart's NetworkPolicy.
ENV SERVER_PORT=8080 \
    MANAGEMENT_SERVER_PORT=8081 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080 8081

HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD curl -fsS http://localhost:8081/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
