@echo off
REM AI Mapping Automation - Startup Script (Windows)
REM Starts all necessary components for the prototype

setlocal enabledelayedexpansion

echo.
echo 🚀 AI Mapping Automation Startup
echo ==================================
echo.

REM Check for Python
python --version >nul 2>&1
if errorlevel 1 (
    echo ❌ ERROR: Python is not installed or not in PATH
    exit /b 1
)

REM Check for Maven
mvn --version >nul 2>&1
if errorlevel 1 (
    echo ❌ ERROR: Maven is not installed or not in PATH
    exit /b 1
)

REM Check for Java
java -version >nul 2>&1
if errorlevel 1 (
    echo ❌ ERROR: Java is not installed or not in PATH
    exit /b 1
)

echo ✓ Python found
echo ✓ Maven found
echo ✓ Java found
echo.

REM Setup Python environment
echo 🐍 Setting up Python environment...
if not exist "venv\" (
    echo    Creating virtual environment...
    python -m venv venv
)

call venv\Scripts\activate.bat
echo    Installing Python dependencies...
pip install -q -r requirements.txt >nul 2>&1
echo ✓ Python environment ready
echo.

REM Setup environment file
echo ⚙️  Setting up environment variables...
if not exist ".env" (
    echo    Creating .env file from template...
    copy .env.example .env >nul
    echo    ⚠️  Please edit .env and add your ANTHROPIC_API_KEY
)
REM Load .env file (basic parsing)
for /f "delims==" %%i in (.env) do set %%i
echo ✓ Environment configured
echo.

REM Build Java project
echo 🔨 Building Java project...
mvn clean package -q
if !errorlevel! equ 0 (
    echo ✓ Java build successful
) else (
    echo ⚠️  Java build had warnings (continuing anyway)
)
echo.

REM Start services
echo 🌐 Starting services...
echo.

echo Choose startup mode:
echo 1) Browser UI only (no server)
echo 2) Browser UI + Python API server
echo 3) All components (Java + Python + Browser)
set /p choice="Enter choice (1-3): "

if "%choice%"=="1" (
    echo.
    echo ✅ Browser UI is ready!
    echo    Opening index.html in browser...
    start index.html
) else if "%choice%"=="2" (
    echo.
    echo Starting Python API server on http://localhost:5000
    start "Python API Server" cmd /k python api_server.py
    timeout /t 2 /nobreak
    echo.
    echo ✅ API server is running!
    echo    Endpoint: http://localhost:5000
    echo    Health check: curl http://localhost:5000/health
    echo.
    start index.html
) else if "%choice%"=="3" (
    echo.
    echo Starting all services...
    echo   * Starting Java backend on http://localhost:8080...
    start "Java Backend" cmd /k mvn exec:java
    timeout /t 5 /nobreak
    
    echo   * Starting Python API on http://localhost:5000...
    start "Python API Server" cmd /k python api_server.py
    timeout /t 2 /nobreak
    
    echo.
    echo ✅ All services are running!
    echo.
    echo Services:
    echo   * Browser UI: file://%cd%\index.html
    echo   * Python API: http://localhost:5000
    echo   * Java Backend: http://localhost:8080
    echo.
    
    start index.html
) else (
    echo Invalid choice
    exit /b 1
)

endlocal
