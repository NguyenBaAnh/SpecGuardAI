# Validation report - Phase 11

| Check | Result |
|---|---|
| OpenAPI V09 exact method/path/operationId comparison | 83/83 matched |
| Java syntax parsing (JDK 21 compiler parse, no dependencies) | 42/42 files parsed |
| JDK-only domain/crypto/XML checks | 28/28 passed |
| Phase 08 V1-V4 migrations | Byte-identical to original ZIP |
| Maven pom XML, Compose and application YAML | Parsed |
| Spring Boot build and dependency resolution | NOT RUN - Maven unavailable and Maven Central DNS blocked |
| Flyway PostgreSQL, MockMvc and Testcontainers | NOT RUN - runtime unavailable |
| RabbitMQ actual publisher/consumer, GitHub HTTP, SMTP | NOT RUN |
| Phase 13 semantic AI and JUnit generation | NOT IMPLEMENTED in phase 11 |

This is not a running backend test report. The JDK-only results apply only to the tested domain functions.
