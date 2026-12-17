@echo off
echo ===================================================
echo   SettleFlow - Starting PostgreSQL + App
echo ===================================================
echo.

cd /d "%~dp0"
docker compose up -d
if %errorlevel% neq 0 (
    echo Could not start Docker Postgres. Make sure Docker Desktop is running or use start-demo.bat.
    pause
    exit /b 1
)

start "SettleFlow Backend (Port 8080)" cmd /k "cd /d "%~dp0backend" && mvnw.cmd spring-boot:run"

if not exist "%~dp0frontend\node_modules" (
    echo Installing frontend dependencies...
    pushd "%~dp0frontend"
    call npm install
    popd
)

start "SettleFlow Frontend (Port 5173)" cmd /k "cd /d "%~dp0frontend" && npm run dev"

timeout /t 5 /nobreak >nul
start http://localhost:5173
