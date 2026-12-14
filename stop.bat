@echo off
title Heart Disease Prediction - Service Stopper
color 0C

echo ===============================================================
echo      HEART DISEASE PREDICTION - STOPPING SERVICES
echo ===============================================================
echo.

echo [1/2] Stopping process on port 5000 (Flask ML Service)...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":5000" ^| findstr "LISTENING"') do (
    taskkill /F /PID %%a >nul 2>&1
)

echo [2/2] Stopping process on port 8080 (Spring Boot)...
for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":8080" ^| findstr "LISTENING"') do (
    taskkill /F /PID %%a >nul 2>&1
)

echo.
echo All Heart Disease Prediction services have been stopped.
timeout /t 2 /nobreak >nul
