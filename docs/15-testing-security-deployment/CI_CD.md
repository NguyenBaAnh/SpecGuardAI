# Continuous integration & delivery

Workflow path: .github/workflows/ci-cd.yml.

```mermaid
flowchart TD
    A[PR or push or manual run] --> T[Test with JDK21 and Node22]
    T --> J{JUnit including Testcontainers + frontend and audit pass?}
    J -->|No| F[Stop, inspect evidence]
    J -->|Yes| S[Secret scan and disposable Docker compose]
    S --> V[HTTP smoke and four Trivy image reports]
    V --> G{Gate passes?}
    G -->|No| F
    G -->|Yes| R{Push version tag?}
    R -->|No| E[CI passed]
    R -->|Yes| U[Upload exact verified images]
    U --> P[Publish to GHCR]
    P --> M[Human-controlled deployment with HTTPS and approval]
```

## Jobs
| Job | Input, operations | Gate / evidence |
|---|---|---|
| test | checked-out tracked source, Java 21 / Maven, Node 22, Testcontainers PostgreSQL; npm ci / test / build | Surefire failure or skipped integration blocks; frontend failure or high npm audit blocks; test-evidence artifact |
| docker-smoke-scan | repo secret scan, isolated random .env, build & wait on service health | Compose config, 15 black-box checks, Trivy JSON for backend/frontend/PostgreSQL/RabbitMQ, block fixable HIGH/CRITICAL; report all others; cleanup of CI project only |
| release | version tag push and both previous jobs succeed; downloaded artifact made with docker save | Load same image bytes, push release tag and commit tag at ghcr.io/<owner>/<repo>-backend and -frontend; no auto deploy |

## Security of workflow
- pull_request trigger, not pull_request_target; checkout persist-credentials false; base permissions contents read. Only release job has packages write; triggered by trusted version tag push.
- Real PAT or Gemini key not needed. Temporary random keys only exist in isolated test runner. No secret values logged; config -q is used. Restrict who can push tags via GitHub repository rulesets.
- Official checkout/setup/upload/download and Trivy actions use version tags; tags and base image tags remain mutable. Review and pin verified full commit SHA and image digests for production supply-chain guarantees. Artifact contains only app images from current tagged build, not environment file or DB dump.
- Scan gate excludes unfixed high/critical from automatic blocking but reports them; human must evaluate risk and supported software requirement before deployment. A green CI run is not a penetration test or production certification.
- All 4 image scans and Github Actions run are NOT_RUN until workflow actually executes. No false green badge.

## GitHub setup
1. At project root, verify .gitignore and `git status`; verify `git check-ignore .env`. Review `git diff --cached --stat` and staged content; never stage actual secret or history of secret.
2. If repo already exists: `git add .github backend frontend scripts docs README_PHASE15.md docker-compose*.yml START_PHASE15.bat SMOKE_PHASE15.ps1 RUN_TESTS_PHASE15.ps1 .gitignore .env.deploy.example` and stage other intended Phase15 files; `git commit -m "Phase 15: verification, security and delivery"`; `git push`. If new repo, make it private if source/dataset not intended public; configure main and remote first.
3. Repo Settings > Actions > General allow workflows; package publishing permission may depend on organization policy. Open Actions > SpecGuardAI CI-CD run, download artifacts. On failures inspect exact failed step and do not bypass.
4. After CI green and with permission to release: `git tag v0.15.0`, `git push origin v0.15.0`. Tag push reruns gates. GitHub Packages displays images when publish succeeds. Use correct lowercased repo names, and do not reuse an existing tag without explicit release policy.
5. To consume images, follow DEPLOYMENT.md; no credentials or server are assumed here.

## NFR and test evidence
No automatic merge, no executing AI-generated test code, no live Gemini/GitHub in CI. Dataset evaluation results from Phase14 unaffected. Testcontainers and smoke fixture credentials not suitable for deployment. Reports may contain synthetic identifiers, keep artifact access consistent with repository visibility.
