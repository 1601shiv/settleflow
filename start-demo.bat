@echo off
echo ===================================================
echo   SettleFlow - Starting Backend (H2 Demo) + Frontend
echo ===================================================
echo.
echo Demo login: aarav@settleflow.dev / password123
echo.

start "SettleFlow Backend (Port 8080)" cmd /k "cd /d "%~dp0backend" && mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev"

if not exist "%~dp0frontend\node_modules" (
    echo Installing frontend dependencies...
    pushd "%~dp0frontend"
    call npm install
    popd
)

start "SettleFlow Frontend (Port 5173)" cmd /k "cd /d "%~dp0frontend" && npm run dev"

echo Waiting a few seconds before opening http://localhost:5173 ...
timeout /t 5 /nobreak >nul
start http://localhost:5173
