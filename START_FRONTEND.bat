@echo off
setlocal
cd /d "%~dp0frontend"
where node >nul 2>nul
if errorlevel 1 (echo Install Node.js 22 LTS or use START_PHASE15.bat. & pause & exit /b 1)
node -e "const [a,b]=process.versions.node.split('.').map(Number);process.exit((a===20&&b>=19)||(a===22&&b>=12)||a>=23?0:1)"
if errorlevel 1 (echo Node 20.19+ or 22.12+ required. Node 22 LTS is recommended. & pause & exit /b 1)
call npm ci
if errorlevel 1 (echo npm ci failed. & pause & exit /b 1)
call npm run dev
