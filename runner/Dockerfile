FROM maven:3.9.9-eclipse-temurin-21 AS deps
RUN curl -fsSL --retry 3 https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/1.12.2/junit-platform-console-standalone-1.12.2.jar -o /junit.jar && java -jar /junit.jar --version
FROM maven:3.9.9-eclipse-temurin-21
COPY --from=deps /junit.jar /junit.jar
COPY run.sh /run.sh
RUN sed -i 's/\r$//' /run.sh && mkdir /jobs && chgrp 10001 /jobs && chmod 0770 /jobs
ENTRYPOINT ["/bin/bash","/run.sh"]
