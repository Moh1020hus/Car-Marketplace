# syntax=docker/dockerfile:1

# --- Stage 1: build the executable jar ---------------------------------------
# Uses the Maven base image so no local JDK/Maven is needed to build. The
# BuildKit cache mount keeps the ~/.m2 dependency cache across rebuilds, so
# only the first build downloads dependencies.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

COPY pom.xml .
COPY src ./src

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -Dmaven.test.skip=true clean package

# --- Stage 2: slim runtime image ---------------------------------------------
# Only a JRE + the jar ship in the final image; the Maven toolchain and source
# stay in the build stage and are discarded.
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app

# curl is only here so the container HEALTHCHECK can probe the actuator endpoint.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Run as a non-root user.
RUN groupadd --system app && useradd --system --gid app --uid 1001 app

COPY --from=build /build/target/souq-sayarat-*.jar /app/app.jar
RUN chown -R app:app /app
USER app

EXPOSE 8080

# JAVA_OPTS is overridable at runtime (e.g. heap tuning). The JVM is container
# memory/CPU aware by default on JDK 17.
ENV JAVA_OPTS=""

HEALTHCHECK --interval=15s --timeout=3s --start-period=45s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
