@echo off
echo ===================================================
echo   SettleFlow - Start with Local PostgreSQL
echo ===================================================
echo.
set "DB_USERNAME="
set /p "DB_USERNAME=Enter PostgreSQL username (press Enter for postgres): "
if "%DB_USERNAME%"=="" set "DB_USERNAME=postgres"

set "DB_PASSWORD="
set /p "DB_PASSWORD=Enter PostgreSQL password: "

start "SettleFlow Backend (Port 8080)" cmd /k "cd /d "%~dp0backend" && mvnw.cmd spring-boot:run"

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
