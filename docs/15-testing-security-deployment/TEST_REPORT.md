# TEST REPORT — SpecGuardAI v0.15.0
**Môn:** Thiết kế & Xây dựng phần mềm, Chủ đề 02  
**Ngày:** 16/12/2026 (giờ Việt Nam)  
**Kết luận:** Đạt kiểm thử đơn vị và kiểm tra build ở phạm vi đã thực hiện. Chưa xác nhận integration hoặc triển khai production.

## 1. Tổng hợp thực nghiệm
| Loại | PASS | FAIL | NOT_RUN | Bằng chứng |
|---|---:|---:|---:|---|
| JUnit Java (domain, security, API contract) | 22 | 0 | 0 | evidence/JUNIT_CONSOLE.txt |
| Node frontend API client | 39 | 0 | 0 | evidence/FRONTEND_TEST.txt |
| Static config guards | 10 | 0 | 0 | evidence/STATIC_CHECKS.txt |
| Build (ECJ Java, TypeScript/Vite) | 2 | 0 | 0 | JAVA_COMPILE.txt, FRONTEND_BUILD.txt |
| Dependency audit npm | 1 | 0 | 0 | NPM_AUDIT_BEFORE.json, NPM_AUDIT_AFTER.json |
| Backend integration (two compound suites) | 0 | 0 | 2 | BackendIntegrationTest.java |
| HTTP smoke (15 checks) | 0 | 0 | 15 | scripts/phase15/smoke_http.py |
| Trivy scans (4 images) | 0 | 0 | 4 | CI config |
| Operations/release checks | 0 | 0 | 7 | deployment and CI guides |
| **Total** | **74** | **0** | **28** | TEST_CASES.csv |

The 102 rows are mixed-level planned checks, not 102 end-to-end tests. 74 performed/102 planned; 74/74 executed passed. The 61 tests (22 JUnit and 39 frontend) are the unit-test subset. This is not code coverage, not a review of all 83 operations and not a security certification. Actual JaCoCo must be produced by a successful Maven run. Phase 14 risk model metrics remain separate.

## 2. Test method and traceability
- Unit (actual): boundary-value, invalid input, JWT signature/expiry, AES-GCM integrity/purpose, Argon2id salt/verification, fixed window and concurrent requests, JaCoCo XML entity/counter protection; contract validation; frontend token refresh/race, URL encoding, role menu and ETag behavior.
- Integration (planned): MockMvc with isolated PostgreSQL via Testcontainers, test fixture pull snapshot with an approved spec rather than live public GitHub. Includes duplicate job prevention, two worker claims, stale versions and pending oracle rejection. Auth tests include unauthorized/forbidden response and one-time refresh rotation.
- System (planned): Compose health, browser proxy and HTTP negative checks. Default local smoke is read-only (5). Write mode creates one unique synthetic account and fills 15 cases. Does not consume Gemini quota.
- External integration and user acceptance (planned): sync a public/authorized repository, attach approved spec, run RULE_BASED and optionally Gemini with real quota, inspect result/job states, confirm expected values before export, verify no merge and no execution. Do not use generated test acceptance as evidence of semantic correctness.

## 3. Dependency findings and mitigation
Before: npm audit reported 2 affected dependencies (1 high, 1 moderate), Vite 5.4.21 and esbuild. After update to Vite 8.4.4, plugin-react 6.3.1 and committed npm lockfile, npm ci, 39/39 and build passed; npm audit metadata reports zero findings at the time of scan. This does not establish absence of vulnerabilities.
Backend: Spring Boot 3.4.5 -> 3.5.16, Bouncy Castle 1.80 -> 1.87. Compiled all 48 Java source files (including test sources) with ECJ and BOM-aligned jars; 22 JUnit run with new dependency set. Full Maven test lifecycle was blocked by dependency-resolution/network TLS issues in this environment. CI uses actual JDK21 Maven and fails on missing/skipped integration tests.
Spring Boot 3.5.16 is the last 3.5 OSS release; RabbitMQ 3.13 community support ended 30/09/2024. These retained/bridged release lines are blockers for internet production. Spring Boot 4.x and supported RabbitMQ migration require dedicated compatibility and restore testing.
 
## 4. Hardening and residual risk
See SECURITY_CHECKLIST.csv. Added peer-based login/registration/reset rate limit (backend 30 requests/60 sec/peer/endpoint and bounded state; Nginx combined authentication limit 15/min with burst 12). 429 response, retry-after; no token printed. It is instance-local and a proxy can group users; no distributed DDoS defense. JWT has max header length and existing active-session checks. Login is Argon2id, JWT HMAC, encryption AES-GCM with purpose; cookie-backed refresh/logout require HMAC CSRF and SameSite=Strict. Backend checks project membership independently from frontend. Parameterized SQL, fixed GitHub host + GET-only. Basic AI code screening is not a security sandbox. Human approval required; no compile/run of generated code. Private diff/spec may leave system only with authorized configuration. CORS allowlist, secure cookie setting for deployment, CSP + clickjacking headers, log path without query. Actual transport TLS, scans and authorization checks require runtime verification.

## 5. Deployment & release
See DEPLOYMENT.md, CI_CD.md, README_PHASE15.md. App containers run non-root with read-only root, tmpfs, dropped privileges; named volumes retained. Local ports loopback only. Deployment-only manifest uses HTTPS ingress and no direct public backend/DB/broker ports. CI tests, scans, uploads artifacts; CD only publishes tested images on a version tag and successful gate; no unattended server deployment.
 
## 6. Acceptance and next steps
- PASS: code compile, JUnit selected 22, frontend 39, build, npm audit and static guard assertions.
- NOT_RUN: Maven full verify, integration at runtime, Docker build/config/health and smoke, Trivy scan, backup/restore, GitHub Actions publish and live Gemini, HTTPS. See evidence/EXECUTION_CONTEXT.txt.
- Run on Windows with existing .env and volumes. Run START_PHASE15.bat, first read-only smoke, then -Write on a test environment to obtain 15 checks; run full Maven/CI and save real reports. Fix all failed checks before releasing. For public deployment additionally use supported dependency branches, vetted/pinned image/action digests, TLS, backup restore and monitored security posture.
- No auto merge; AI tests are suggestions only.
 
## References
Docker Compose startup order: https://docs.docker.com/compose/how-tos/startup-order  
NGINX rate limit: https://nginx.org/en/docs/http/ngx_http_limit_req_module.html  
Vite system requirements: https://vite.dev/guide/  
Spring Boot end of OSS line: https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/  
RabbitMQ lifecycle: https://www.rabbitmq.com/release-information  
GitHub package publishing: https://docs.github.com/en/packages/managing-github-packages-using-github-actions-workflows/publishing-and-installing-a-package-with-github-actions  
Trivy workflow: https://github.com/aquasecurity/trivy-action
