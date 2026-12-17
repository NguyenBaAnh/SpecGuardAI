# Release checklist v0.15.0
- [x] Reproducible frontend dependency lock and npm audit evidence.
- [x] 22 Java unit tests, 39 API-client tests, complete ECJ Java compile.
- [x] Local/deploy Compose and workflow YAML parse; code and static safeguards reviewed.
- [ ] Run full Maven verification with Testcontainers and inspect JaCoCo.
- [ ] Build all Docker images and confirm health of 4 services, run HTTP smoke 15/15.
- [ ] Run Trivy secret + image scans, fix applicable high/critical findings.
- [ ] Run GitHub workflow on owned repository, verify GHCR pushes after tag.
- [ ] UAT with approved public/sample PR + real spec and human-reviewed test export.
- [ ] Validate secure-cookie behavior and ingress HTTPS in deployment staging.
- [ ] Resolve Spring Boot/RabbitMQ supported-version blockers; pin verified action and image digests.
- [ ] Verify recovery, backup restore and credentials rotation without data loss.

Status at 16/12/2026: implementation candidate, local-demo scope. Local integration and public deployment are NOT yet accepted.
