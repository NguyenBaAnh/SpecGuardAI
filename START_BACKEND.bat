@echo off
cd /d "%~dp0"
if not exist .env (
  echo Run SETUP_ENV.ps1 first in PowerShell.
  exit /b 1
)
docker compose up -d --build
if errorlevel 1 exit /b 1
echo Check logs: docker compose logs -f backend
echo API: http://localhost:8080/api/v1
