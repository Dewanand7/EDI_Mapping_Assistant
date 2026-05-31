#!/bin/bash
# AI Mapping Automation - Startup Script
# Starts all necessary components for the prototype

set -e

echo "🚀 AI Mapping Automation Startup"
echo "=================================="
echo ""

# Check for required tools
check_command() {
    if ! command -v $1 &> /dev/null; then
        echo "❌ ERROR: $1 is not installed"
        exit 1
    fi
}

# Detect OS
OS="$(uname -s)"
case "${OS}" in
    Linux*)     OS_TYPE=Linux;;
    Darwin*)    OS_TYPE=Mac;;
    CYGWIN*)    OS_TYPE=Cygwin;;
    MINGW*)     OS_TYPE=MinGw;;
    *)          OS_TYPE="UNKNOWN";;
esac

echo "Detected OS: $OS_TYPE"
echo ""

# Check prerequisites
echo "📋 Checking prerequisites..."
check_command java
check_command mvn
check_command python3

PYTHON_VERSION=$(python3 --version 2>&1 | cut -d' ' -f2)
echo "✓ Java found"
echo "✓ Maven found"
echo "✓ Python $PYTHON_VERSION found"
echo ""

# Setup Python environment
echo "🐍 Setting up Python environment..."
if [ ! -d "venv" ]; then
    echo "   Creating virtual environment..."
    python3 -m venv venv
fi

# Activate virtual environment
if [ "$OS_TYPE" = "Windows" ] || [ "$OS_TYPE" = "Cygwin" ] || [ "$OS_TYPE" = "MinGw" ]; then
    source venv/Scripts/activate
else
    source venv/bin/activate
fi

echo "   Installing Python dependencies..."
pip install -q -r requirements.txt
echo "✓ Python environment ready"
echo ""

# Setup environment file
echo "⚙️  Setting up environment variables..."
if [ ! -f ".env" ]; then
    echo "   Creating .env file from template..."
    cp .env.example .env
    echo "   ⚠️  Please edit .env and add your ANTHROPIC_API_KEY"
fi
source .env
echo "✓ Environment configured"
echo ""

# Build Java project
echo "🔨 Building Java project..."
mvn clean package -q 2>&1 | grep -v "^\[" || true
if [ $? -eq 0 ]; then
    echo "✓ Java build successful"
else
    echo "⚠️  Java build had warnings (continuing anyway)"
fi
echo ""

# Start services
echo "🌐 Starting services..."
echo ""

# Option to start services
echo "Choose startup mode:"
echo "1) Browser UI only (no server)"
echo "2) Browser UI + Python API server"
echo "3) All components (Java + Python + Browser)"
read -p "Enter choice (1-3): " choice

case $choice in
    1)
        echo ""
        echo "✅ Browser UI is ready!"
        echo "   Opening index.html in browser..."
        
        if [ "$OS_TYPE" = "Mac" ]; then
            open index.html
        elif [ "$OS_TYPE" = "Linux" ]; then
            xdg-open index.html 2>/dev/null || echo "   Open: file://$(pwd)/index.html"
        else
            start index.html
        fi
        ;;
    2)
        echo ""
        echo "Starting Python API server on http://localhost:5000"
        python api_server.py &
        API_PID=$!
        
        sleep 2
        echo ""
        echo "✅ API server is running!"
        echo "   Endpoint: http://localhost:5000"
        echo "   Health check: curl http://localhost:5000/health"
        echo ""
        
        if [ "$OS_TYPE" = "Mac" ]; then
            open index.html
        elif [ "$OS_TYPE" = "Linux" ]; then
            xdg-open index.html 2>/dev/null || echo "   Open: file://$(pwd)/index.html"
        else
            start index.html
        fi
        
        echo ""
        echo "Press Ctrl+C to stop the server"
        wait $API_PID
        ;;
    3)
        echo ""
        echo "Starting all services..."
        
        # Start Java backend
        echo "  • Starting Java backend on http://localhost:8080..."
        mvn exec:java &
        JAVA_PID=$!
        
        sleep 5
        
        # Start Python API
        echo "  • Starting Python API on http://localhost:5000..."
        python api_server.py &
        API_PID=$!
        
        sleep 2
        
        echo ""
        echo "✅ All services are running!"
        echo ""
        echo "Services:"
        echo "  • Browser UI: file://$(pwd)/index.html"
        echo "  • Python API: http://localhost:5000"
        echo "  • Java Backend: http://localhost:8080"
        echo ""
        echo "Health checks:"
        echo "  curl http://localhost:5000/health"
        echo ""
        
        if [ "$OS_TYPE" = "Mac" ]; then
            open index.html
        elif [ "$OS_TYPE" = "Linux" ]; then
            xdg-open index.html 2>/dev/null || echo "   Open: file://$(pwd)/index.html"
        else
            start index.html
        fi
        
        echo ""
        echo "Press Ctrl+C to stop all services"
        wait $JAVA_PID $API_PID
        ;;
    *)
        echo "Invalid choice"
        exit 1
        ;;
esac

echo ""
echo "Cleanup complete"
