# SpecGuard AI - Phase 11 / Backend Service

**Document:** SGA-BE-001 | **Release:** 0.11.0 | **Baseline:** Phase 08 (V1-V4 SQL), Phase 09 (OpenAPI), Phase 10 (UI). The source code is an implementation baseline for phase 11, not an end-to-end production certification.

## 1. Run on Windows 10/11

Recommended: Docker Desktop using Linux containers, with Docker Compose v2. Allow network access to Docker Hub and Maven Central on the first build. Java 21 and Maven 3.9+ are required only for the local Maven workflow, not for Docker.

1. Extract the ZIP and merge `SpecGuardAI/` into the existing repository. Inspect existing root config before replacing it. Keep all phase 01-10 documentation.
2. Open PowerShell at the project root. Execute:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_ENV.ps1
```

Enter the admin email and a separate project creator email. The script generates random database/RabbitMQ credentials, JWT and encryption keys, and an admin password. It refuses to overwrite `.env`. Keep `.env` private and back up the encryption key securely; losing it prevents decrypting repository/API credentials. No default password or API key is shipped.

3. Start Docker Desktop, then:

```powershell
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

4. After the backend reports successful startup, verify:

```powershell
curl.exe http://localhost:8080/health
```

Expected shape: `{"status":"UP","database":"UP","version":"0.11.0","analysisMode":"RULE_BASED"}`. This checks the database, not GitHub, RabbitMQ, SMTP or Gemini readiness. RabbitMQ management UI is on http://localhost:15672 (credentials from `.env`). Backend listens at `http://localhost:8080/api/v1`. The local ports are bound to loopback. `START_BACKEND.bat` and `STOP_BACKEND.bat` are shortcuts. `docker compose down` retains volumes; **do not** add `-v` unless intentionally deleting database and queue data.

5. Use Phase 09 `POSTMAN_COLLECTION.json` and `OPENAPI.yaml`. The exact V09 contract is also copied as JSON into `backend/src/main/resources/api-contract.json`. For the core scenario use `SMOKE_API.ps1` at the root. It is an HTTP smoke script for the running app and has not been executed in the authoring environment.

### Local Maven (optional)

```powershell
docker compose up -d db rabbitmq
Get-Content .env | ForEach-Object {
  if ($_ -match '^([A-Z_]+)=(.*)$') { [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process') }
}
$env:DATABASE_URL='jdbc:postgresql://localhost:5432/specguard'
$env:RABBIT_HOST='localhost'
mvn -f backend/pom.xml clean test
mvn -f backend/pom.xml spring-boot:run
```

Keep `SECURE_COOKIES=false` only for local HTTP. Use HTTPS, secure cookies, a reverse proxy, controlled origins, stronger resource limits, backups, key rotation and a real secret manager before production. CORS default is the React development origin `http://localhost:5173`. Use the same hostname consistently for frontend and API (`localhost`, not a mix with `127.0.0.1`). Refresh and logout use `sg_refresh` HttpOnly and `sg_csrf` cookies plus the `X-CSRF-Token` header. Access JWTs expire in 15 minutes; refresh rotation revokes the previous session (including its access JWT). Do not store tokens in logs or Git.

## 2. Demo flow (actual endpoints)

| Step | Endpoint | Prerequisite / expected result |
|---|---|---|
| 1 | POST /auth/register | Register the configured creator email, password >=12 characters; role is USER |
| 2 | POST /auth/login | Access token + refresh/CSRF cookies |
| 3 | POST /projects | Creator allowlist; creates LEAD membership and default risk policy atomically |
| 4 | POST /projects/{projectId}/specifications | Creates DRAFT v1; use latestVersionId |
| 5 | POST /spec-versions/{id}/criteria | `If-Match: "0"`; response ETag updates |
| 6 | POST /spec-versions/{id}/contracts | Optional method contract and criterionIds; use latest ETag |
| 7 | POST /spec-versions/{id}/submit | Draft with content and >=1 AC |
| 8 | POST /spec-versions/{id}/approve | LEAD only, current ETag |
| 9 | POST /projects/{id}/repositories | GITHUB, owner/name, optional fine-grained read token |
| 10 | POST /repositories/{id}/sync | Live GitHub GET calls, bounded sync; inspect warnings/partial |
| 11 | GET /repositories/{id}/pulls | Select actual PR and its ID |
| 12 | GET /pulls/{prId}/spec-links | Get ETag; PUT same endpoint with approved specVersionIds |
| 13 | POST /pulls/{prId}/analyze | Body `{"strategy":"RULE_BASED"}`; 202 + job ID |
| 14 | GET /jobs/{id} | PENDING/RUNNING/COMPLETED/FAILED, then resultId |
| 15 | GET /analyses/{id}/risk | Actual rule-based score and feature mask |
| 16 | GET /analyses/{id}/compliance | UNKNOWN until semantic analysis or human assessment |

The Phase 11 engine **does not call Gemini, infer semantic compliance, or create JUnit candidates**. Requests for HYBRID/LLM_ONLY return 503 explicitly. Test revision/decision/export APIs work with existing candidate records; phase 13 will supply generated candidates. Test fixtures used by integration tests are explicitly human-authored. No repository writes, external review submissions, automatic merge, or execution of candidate code exist. The generated snippets are exports for manual integration only.

## 3. Architecture and code structure

```text
backend/
  pom.xml
  Dockerfile
  src/main/java/vn/edu/hust/specguard/
    SpecGuardApplication.java
    api/                 9 controllers + health; Call, contract validation, errors
    application/         identity, project, spec, Git, analysis, review, analytics, admin
    domain/              DiffInspector, RiskStrategy, RuleBasedRiskStrategy, JacocoReader
    infrastructure/      Database (JdbcTemplate), GitProvider, GitHubAdapter, Rabbit config
    security/            JWT, Argon2id, crypto, access filter, secret storage
  src/main/resources/
    application.yml
    api-contract.json
    db/migration/V1..V5
  src/test/java/         JUnit and PostgreSQL Testcontainers/MockMvc scenarios
  tools/                 JDK-only smoke and syntax checks
```

HTTP -> Spring Security JWT filter -> ControllerSupport -> module controller -> transactional service -> Database / GitProvider / domain strategy. The DB adapter uses Spring JDBC, not Hibernate, to keep the Phase 08 SQL invariants and explicit lock/transaction behavior visible. This is a deliberate implementation change from the original JPA proposal; update ADR-003 and the OO mapping before final baseline. Services currently own SQL queries and use the shared Database adapter; typed aggregate repositories and DTO records remain a refactoring task. Controllers enforce the implemented subset of the V09 JSON Schema constraints using the bundled contract, not a certified full JSON Schema 2020-12 validator. No schema-driven SQL or arbitrary table names come from clients.

### Patterns and responsibilities

| Pattern | Implementation | Responsibility |
|---|---|---|
| Adapter | GitProvider, GitHubAdapter | Normalize GitHub reads behind a port; GitLab not enabled |
| Strategy | RiskStrategy, RuleBasedRiskStrategy | Mask missing features and calculate weighted risk |
| Facade / application service | AnalysisService | Freeze input IDs and create job/outbox atomically |
| Repository / data access adapter | Database | Parameterized SQL, pagination, JSON/UUID mapping; typed repositories deferred |
| Transactional Outbox | AnalysisService, WorkerTransactions | Persist job + message together; publisher confirms; retry/lease |
| State machine | SpecVersion, analysis_jobs, test_candidates constraints + services | Guard transitions and revisions |

## 4. Data model and alignment

V1-V4 are copied **byte-for-byte** from Phase 08. Flyway V5 adds three tables (`encrypted_secrets`, `pr_commits`, `spec_return_reasons`) and additive metadata columns. The 39 original tables remain; the total after V5 is 42. If an earlier database was created manually without Flyway history, do not blindly baseline or delete it; use a clean test DB or reconcile existing migrations with the team.

| Gap | Phase 11 treatment | Status |
|---|---|---|
| GAP-01 project creator | Explicit environment allowlist; no privilege on registration | Implemented source |
| GAP-02 risk modules | Immutable JSONB prefix list in policy; weights sum 1 | Implemented source |
| GAP-03 AI metadata | Add category/suggestion, test technique/objective/steps, test_gaps columns | Storage prepared; semantic output deferred |
| GAP-04 impact labels | P1 endpoint returns 501 | Deferred |
| GAP-05 commit history/reason | pr_commits and spec_return_reasons; observed events only | Implemented source; no complete GitHub timeline |
| GAP-06 secret/quota | AES-256-GCM encrypted secrets; master key outside DB; AI config versioning | Storage implemented; external secret manager and actual LLM quotas deferred |
| GAP-07 ETag/freshness | Lock parent, increment version; existing stale trigger + result check | Implemented source; race tests pending |
| GAP-08 CSRF/password reset | HMAC-bound CSRF token, refresh rotation, optional SMTP | Implemented source; SMTP must be configured/tested |

GitHub requests are GET-only, fixed `api.github.com`, no redirects, no global token shared between projects. Users must supply a read-only fine-grained token for private repos; actual token permissions cannot be proven exhaustively by reading repository metadata. Git sync is limited by `GITHUB_PR_CAP` (10 by default, latest updated PRs) and `GITHUB_PAGE_CAP` (2 pages per list, 100 items per page); incomplete results are flagged. A network failure rolls back that sync. Because snapshots are immutable, a previously incomplete snapshot with the same SHA pair is not rewritten automatically. History is limited to observed opened/closed/merged and commit events, not all GitHub timeline events. API calls currently occur inside the sync transaction, which favors consistency over latency; optimize fetch/persist separation at the next iteration.

## 5. Job semantics

Request: lock project, capture current PR snapshot and approved linked spec versions, select latest risk policy/config, compute SHA-256 fingerprint. If an equivalent PENDING/RUNNING job exists, return it. Otherwise insert job + frozen spec links + outbox event in one transaction. Relay sends persistent queue messages with job ID/attempt, marks published after broker confirmation. Worker atomically claims a pending attempt and sets a lease. Completion requires the matching unexpired lease and checks current PR/spec set while holding the project lock. Expired lease is recovered; maximum three attempts. Duplicate/out-of-order messages cannot claim a different attempt. A completed analysis can be STALE; review decisions and exports require CURRENT. No LLM request occurs in the rule-based worker.

Risk uses available features: observed change size, Java test-file change signal (not coverage), configured critical path prefixes. Missing complexity/spec/LLM features are excluded from the weighted denominator. Partial context produces warnings; the score is an engineering heuristic, not calibrated model probability. Dashboard uses actual stored PR/review/coverage records and returns null where denominators are zero. JaCoCo report import verifies a SHA resolves in repository context; a report's authenticity and claimed source commit still require a trusted CI process.

## 6. Testing and limits

* `mvn -f backend/pom.xml test` runs JUnit and a Testcontainers PostgreSQL integration scenario when Docker is available. A Docker-unavailable test may be skipped; inspect Maven/Surefire reports. The scenario uses an explicit DB fixture for PR/test candidate, not a fake GitHub call or AI result.
* `backend/tools/JdkSmoke.java` is independently runnable using only JDK 21. The 28 cases actually run are in `JDK_SMOKE_RESULT.txt`.
* The full Spring Boot Maven build, Flyway application, MockMvc/Testcontainers, RabbitMQ delivery, external GitHub, and SMTP have not been executed in the authoring environment (Maven and PostgreSQL/Docker absent, Maven Central DNS blocked). They are required acceptance steps before treating the backend as running. Do not treat the static route inventory as a pass rate.
* The in-memory rate limiter is per instance and only after request parsing; use gateway limits for multi-instance/production. Full security testing, reliable email outbox, database concurrency/race tests, validated OpenAPI response schemas, and live E2E tests remain pending.
* No actual Gemini output, AI risk accuracy, production throughput, or test coverage percentage is claimed.
