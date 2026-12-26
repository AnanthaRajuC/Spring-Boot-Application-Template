# syntax=docker/dockerfile:1

# ---- Build stage: compile and package the executable jar ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/spring-boot-application-template-latest.jar extract --layers --launcher --destination target/extracted

# ---- Runtime stage: JRE only, non-root user ----
FROM eclipse-temurin:21-jre

LABEL org.opencontainers.image.title="Spring Boot Application Template" \
      org.opencontainers.image.description="Template for a typical Spring Boot web application with everything set up for rapid development." \
      org.opencontainers.image.source="https://github.com/AnanthaRajuC/Spring-Boot-Application-Template" \
      org.opencontainers.image.authors="arcswdev@gmail.com"

# Security fixes published since the base image was built. Pebble, a service manager the image ships, is not used.
RUN apt-get update && apt-get -y upgrade && rm -rf /var/lib/apt/lists/* /usr/bin/pebble

RUN useradd --system --uid 10001 --create-home sbat
WORKDIR /app

# Layers ordered from least to most frequently changing for better caching.
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./

# A container logs to the console, where the runtime collects it. To log to a file as well, mount a writable
# directory and set LOGGING_FILE_NAME.
ENV LOGGING_FILE_NAME=""
# An image run without a profile must not start the local test setup, whose demo administrators have the password
# "password". Production refuses to start until it is configured. To try the image: -e SPRING_PROFILES_ACTIVE=test
ENV SPRING_PROFILES_ACTIVE=production

USER sbat
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s \
  CMD curl -fsS "http://localhost:${PORT:-8080}/actuator/health" || curl -fksS "https://localhost:${PORT:-8080}/actuator/health" || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
