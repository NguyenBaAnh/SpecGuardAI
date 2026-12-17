@echo off
setlocal
cd /d "%~dp0"
if not exist .env (
 echo Missing .env. Run SETUP_ENV.ps1 if this is a new installation. Do not overwrite an existing .env.
 pause
 exit /b 1
)
docker compose -f docker-compose.yml -f docker-compose.frontend.yml config -q
if errorlevel 1 goto failed
docker compose -f docker-compose.yml -f docker-compose.frontend.yml up -d --build --wait --wait-timeout 240
if errorlevel 1 goto failed
docker compose -f docker-compose.yml -f docker-compose.frontend.yml ps
echo Open http://localhost:5173
echo Health: http://localhost:5173/health
pause
exit /b 0
:failed
echo Startup failed. Check docker compose -f docker-compose.yml -f docker-compose.frontend.yml logs --tail=100
pause
exit /b 1
