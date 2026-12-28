@echo off
setlocal
cd /d "%~dp0"
if not exist .env (echo Run powershell.exe -NoProfile -File .\SETUP_ENV.ps1 first. & pause & exit /b 1)
for %%F in (docker-compose.yml docker-compose.frontend.yml runner\Dockerfile backend\Dockerfile frontend\Dockerfile) do (
  if not exist "%%F" (echo Missing %%F. Extract the complete source archive. & pause & exit /b 1)
)
docker info >nul 2>&1
if errorlevel 1 (echo Start Docker Desktop with Linux containers and wait for the engine. & pause & exit /b 1)
echo First build downloads dependencies and may take several minutes.
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build --wait
if errorlevel 1 (
  echo Check Docker output above. If a port is in use, stop the older instance before retrying.
  echo Required ports: 5173, 8080, 5433, 5672, 15672.
  pause
  exit /b 1
)
echo Frontend: http://localhost:5173
echo Backend: http://localhost:8080/health
docker compose -f docker-compose.yml -f docker-compose.frontend.yml ps
