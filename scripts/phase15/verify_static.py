"""Verify packaging and local constraints. Does NOT replace Docker or live testing."""
from pathlib import Path
import json, re
R=Path(__file__).resolve().parents[2]
def read(path):return (R/path).read_text(encoding="utf-8")
def check(id, test):
    assert test,id
    print("PASS",id)
check("CFG-01-lockfile", json.loads(read("frontend/package-lock.json"))["packages"][""]["devDependencies"]==json.loads(read("frontend/package.json"))["devDependencies"])
check("CFG-02-ci-release-guard", "packages: write" in read(".github/workflows/ci-cd.yml") and "needs: [test, docker-smoke-scan]" in read(".github/workflows/ci-cd.yml"))
check("CFG-03-secret-files-ignored", ".env.*" in read(".gitignore") and "!.env.deploy.example" in read(".gitignore"))
check("CFG-04-deploy-private-services", sum(1 for line in read("docker-compose.deploy.yml").splitlines() if line.lstrip().startswith("ports:"))==1)
check("CFG-05-deploy-secure-cookies", 'SECURE_COOKIES: "true"' in read("docker-compose.deploy.yml"))
check("CFG-06-nonroot-images", "USER 10001:10001" in read("backend/Dockerfile") and "USER nginx" in read("frontend/Dockerfile"))
check("CFG-07-read-only-git", "req.GET().build()" in read("backend/src/main/java/vn/edu/hust/specguard/infrastructure/GitHubAdapter.java") and ".POST(" not in read("backend/src/main/java/vn/edu/hust/specguard/infrastructure/GitHubAdapter.java"))
check("CFG-08-health-dependencies", "condition: service_healthy" in read("docker-compose.frontend.yml") and "HEALTHCHECK" in read("backend/Dockerfile"))
check("CFG-09-query-log-redaction", "$request_method $uri" in read("frontend/nginx.conf") and "$request_uri" not in read("frontend/nginx.conf"))
check("CFG-10-ai-human-gate", "needs_confirmation" in read("backend/src/main/java/vn/edu/hust/specguard/application/ReviewService.java") and "true)" in read("backend/src/main/java/vn/edu/hust/specguard/application/WorkerTransactions.java"))
