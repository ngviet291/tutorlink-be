@echo off
setlocal
title TutorLink Server

cd /d "%~dp0"

where docker >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Docker was not found. Install Docker Desktop and try again.
    goto :failed
)

docker info >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Docker is not running. Start Docker Desktop and try again.
    goto :failed
)

if not exist ".env" (
    echo [ERROR] .env file is missing. Create it from your deployment configuration first.
    goto :failed
)

set "OLLAMA_MODEL=bge-m3"
if not "%~1"=="" set "OLLAMA_MODEL=%~1"

echo [1/4] Pulling Docker images...
docker compose pull postgres redis ollama backend
if errorlevel 1 goto :failed

echo [2/4] Starting PostgreSQL, Redis, and Ollama...
docker compose up -d postgres redis ollama
if errorlevel 1 goto :failed

echo [3/4] Waiting for Ollama to become ready...
set /a ATTEMPTS=0
:wait_ollama
docker compose exec -T ollama ollama list >nul 2>&1
if not errorlevel 1 goto :pull_model
set /a ATTEMPTS+=1
if %ATTEMPTS% GEQ 60 (
    echo [ERROR] Ollama did not become ready within 5 minutes.
    goto :failed
)
timeout /t 5 /nobreak >nul
goto :wait_ollama

:pull_model
echo Pulling Ollama model %OLLAMA_MODEL%...
docker compose exec -T ollama ollama pull "%OLLAMA_MODEL%"
if errorlevel 1 goto :failed

echo [4/4] Starting backend...
docker compose up -d backend
if errorlevel 1 goto :failed

echo.
echo Server startup requested successfully.
echo API: http://localhost:8080
echo Health: http://localhost:8080/api/actuator/health
echo View logs with: docker compose logs -f backend
echo.
echo Press any key to follow backend logs (Ctrl+C to stop viewing logs)...
pause >nul
docker compose logs -f backend
goto :end

:failed
echo.
echo [ERROR] Startup failed. Review the Docker output above.
echo.
pause
exit /b 1

:end
pause
exit /b 0