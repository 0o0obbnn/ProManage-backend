#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
PROJECT_ROOT="$(cd "${BACKEND_ROOT}/.." && pwd)"
BACKEND_ENV_FILE="${BACKEND_ROOT}/.env"
FRONTEND_ENV_FILE="${PROJECT_ROOT}/promanage-frontend-react/.env.development"

echo "== ProManage Integration Preflight =="
echo "PWD: $(pwd)"
echo

echo "[1/5] Runtime"
echo "JAVA_HOME=${JAVA_HOME:-<empty>}"
if command -v java >/dev/null 2>&1; then
  if ! java -version 2>&1 | head -n 1; then
    echo "java: command exists but runtime is unavailable"
  fi
else
  echo "java: NOT FOUND"
fi

if command -v mvn >/dev/null 2>&1; then
  if ! mvn -version | head -n 2; then
    echo "mvn: command exists but runtime is unavailable"
  fi
else
  echo "mvn: NOT FOUND"
fi

if command -v node >/dev/null 2>&1; then
  node -v
else
  echo "node: NOT FOUND"
fi

if command -v npm >/dev/null 2>&1; then
  npm -v
else
  echo "npm: NOT FOUND"
fi
echo

echo "[2/5] Port 8080"
lsof -nP -iTCP:8080 -sTCP:LISTEN || echo "8080: free"
echo

echo "[3/5] Port 3000"
lsof -nP -iTCP:3000 -sTCP:LISTEN || echo "3000: free"
echo

echo "[4/5] Backend env source"
if [[ -f "${BACKEND_ENV_FILE}" ]]; then
  echo "${BACKEND_ENV_FILE} present"
  grep -E '^(DB_URL|DB_USERNAME|JWT_SECRET|JWT_EXPIRATION|JWT_REFRESH_EXPIRATION)=' "${BACKEND_ENV_FILE}" || true
else
  echo "${BACKEND_ENV_FILE} missing"
fi
echo

echo "[5/5] Frontend env source"
if [[ -f "${FRONTEND_ENV_FILE}" ]]; then
  echo "${FRONTEND_ENV_FILE} present"
  grep -E '^(VITE_API_BASE_URL|VITE_API_PROXY_TARGET|VITE_USE_MOCK|VITE_WS_URL)=' "${FRONTEND_ENV_FILE}" || true
else
  echo "${FRONTEND_ENV_FILE} missing"
fi

echo
echo "Preflight done."
