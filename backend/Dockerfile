FROM maven:3.9.9-eclipse-temurin-21@sha256:3a4ab3276a087bf276f79cae96b1af04f53731bec53fb2e651aca79e4b10211e AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
COPY tools/HealthProbe.java /tmp/HealthProbe.java
RUN --mount=type=cache,id=specguard-maven,target=/root/.m2/repository,sharing=locked \
    mvn -B -DskipTests package && mkdir -p /probe && javac -d /probe /tmp/HealthProbe.java
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system --gid 10001 specguard && useradd --system --uid 10001 --gid 10001 --no-create-home specguard
COPY --from=build --chown=10001:10001 /app/target/specguard-backend-0.15.0.jar /app/app.jar
COPY --from=build --chown=10001:10001 /probe/HealthProbe.class /app/HealthProbe.class
RUN mkdir /jobs && chgrp 10001 /jobs && chmod 0770 /jobs
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=6s --start-period=60s --retries=5 CMD ["java","-cp","/app","HealthProbe"]
ENTRYPOINT ["java","-jar","/app/app.jar"]
