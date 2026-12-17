# SpecGuard AI / Phase 11

See [Backend implementation and setup](docs/11-backend/README.md).

Quick start on Windows with Docker Desktop:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\SETUP_ENV.ps1
docker compose up -d --build
docker compose logs -f backend
curl.exe http://localhost:8080/health
```

Do not commit `.env`. This source baseline requires Maven/Docker/PostgreSQL runtime verification. For analysis use `RULE_BASED`; Gemini and automatic JUnit generation are phase 13. Preserve existing phase 01-10 documents when merging this package.
