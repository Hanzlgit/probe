#!/bin/bash
# Smoke test: verify the walking skeleton end-to-end
# Prerequisites: docker compose services are running
set -e

BASE_URL="${BASE_URL:-http://localhost}"

echo "=== SRE Probe Platform Smoke Test ==="
echo "Base URL: $BASE_URL"
echo ""

# Test 1: Each backend service health endpoint (direct)
echo "--- Test 1: Backend health endpoints (direct) ---"
for PORT in 8080 8081 8082 8083; do
  HEALTH=$(curl -sf "http://localhost:$PORT/actuator/health" 2>&1 || echo "FAIL")
  if echo "$HEALTH" | grep -q '"status":"UP"'; then
    echo "  PASS: localhost:$PORT -> UP"
  else
    echo "  FAIL: localhost:$PORT -> $HEALTH"
    exit 1
  fi
done

# Test 2: Nginx proxy to monitor-api
echo ""
echo "--- Test 2: Nginx /api proxy ---"
API_HEALTH=$(curl -sf "$BASE_URL/api/actuator/health" 2>&1 || echo "FAIL")
if echo "$API_HEALTH" | grep -q '"status":"UP"'; then
  echo "  PASS: $BASE_URL/api/actuator/health -> UP"
else
  echo "  FAIL: $BASE_URL/api/actuator/health -> $API_HEALTH"
  exit 1
fi

# Test 3: Frontend serves index.html
echo ""
echo "--- Test 3: Frontend static files ---"
FRONTEND=$(curl -sf "$BASE_URL/" 2>&1 || echo "FAIL")
if echo "$FRONTEND" | grep -q 'SRE Probe Platform'; then
  echo "  PASS: $BASE_URL/ -> serves frontend"
else
  echo "  FAIL: $BASE_URL/ -> no frontend content"
  exit 1
fi

echo ""
echo "=== All smoke tests PASSED ==="
