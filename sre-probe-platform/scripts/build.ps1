# PowerShell build script (Windows)
$ErrorActionPreference = "Stop"
$ProjectDir = Resolve-Path "$PSScriptRoot\.."

Write-Host "=== Step 1: Build all Spring Boot services ===" -ForegroundColor Cyan
Set-Location $ProjectDir
mvn package -q -DskipTests

Write-Host ""
Write-Host "=== Step 2: Build Vue frontend ===" -ForegroundColor Cyan
Set-Location "$ProjectDir\frontend"
npm install --silent
npm run build

Write-Host ""
Write-Host "=== Step 3: Build Docker images ===" -ForegroundColor Cyan
Set-Location $ProjectDir
docker build -t sre-probe/monitor-api:latest -f docker/monitor-api.Dockerfile .
docker build -t sre-probe/scheduler-service:latest -f docker/scheduler-service.Dockerfile .
docker build -t sre-probe/probe-worker:latest -f docker/probe-worker.Dockerfile .
docker build -t sre-probe/target-simulator:latest -f docker/target-simulator.Dockerfile .
docker build -t sre-probe/nginx:latest -f nginx/Dockerfile .

Write-Host ""
Write-Host "=== Build complete ===" -ForegroundColor Green
Write-Host "Start with: docker compose up -d"
