#!/bin/bash
# Build the entire walking skeleton: Maven, frontend, Docker images
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

echo "=== Step 1: Build all Spring Boot services ==="
cd "$PROJECT_DIR"
mvn package -q -DskipTests

echo ""
echo "=== Step 2: Build Vue frontend ==="
cd "$PROJECT_DIR/frontend"
npm install --silent
npm run build

echo ""
echo "=== Step 3: Build Docker images ==="
cd "$PROJECT_DIR"
docker build -t sre-probe/monitor-api:latest -f docker/monitor-api.Dockerfile .
docker build -t sre-probe/scheduler-service:latest -f docker/scheduler-service.Dockerfile .
docker build -t sre-probe/probe-worker:latest -f docker/probe-worker.Dockerfile .
docker build -t sre-probe/target-simulator:latest -f docker/target-simulator.Dockerfile .
docker build -t sre-probe/nginx:latest -f nginx/Dockerfile .

echo ""
echo "=== Build complete ==="
echo "Start with: docker compose up -d"
