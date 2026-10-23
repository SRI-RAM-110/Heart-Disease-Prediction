@echo off
title HeartRisk Prediction - Service Launcher
color 0B

echo ===============================================================
echo      HEARTRISK PREDICTION - SYSTEM LAUNCHER
echo ===============================================================
echo.

:: 1. Check MongoDB
echo [1/3] Checking MongoDB Database Service...
sc query "MongoDB" | find "RUNNING" >nul
if %ERRORLEVEL% equ 0 (
    echo       MongoDB service is active and running.
) else (
    echo       [WARNING] MongoDB service was not detected in running state.
    echo       Attempting to start MongoDB service...
    net start MongoDB >nul 2>&1
)
echo.

:: 2. Launch Flask ML Microservice (Port 5000)
echo [2/3] Starting Flask ML Microservice on port 5000...
start "HeartRisk - Flask ML Service (Port 5000)" cmd /k "cd /d %~dp0ml-service && python app.py"

:: Give Flask a brief moment to load pickled models
timeout /t 3 /nobreak >nul

:: 3. Launch Spring Boot Backend (Port 8080)
echo [3/3] Starting Spring Boot Backend on port 8080...
start "HeartRisk - Spring Boot Backend (Port 8080)" cmd /k "cd /d %~dp0backend && mvn spring-boot:run"

echo.
echo ===============================================================
echo Services are initializing in separate command windows.
echo Opening HeartRisk Web App in your browser...
echo ===============================================================
echo.

:: Wait for Spring Boot to start listening and open browser
timeout /t 6 /nobreak >nul
start http://localhost:8080/

echo Setup complete! Keep the opened service windows running.
echo To stop services, run 'stop.bat' or close the terminal windows.
pause
