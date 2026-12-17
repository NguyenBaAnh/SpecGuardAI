@echo off
setlocal
cd /d "%~dp0"
if not exist .env (echo Run SETUP_ENV.ps1 from Phase 11 first. & pause & exit /b 1)
if not exist docker-compose.yml (echo Merge Phase 11 first. & pause & exit /b 1)
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build
if errorlevel 1 (echo Build failed. Check Docker logs. & pause & exit /b 1)
echo Frontend: http://localhost:5173
echo Backend: http://localhost:8080/health
docker compose -f docker-compose.yml -f docker-compose.frontend.yml ps
