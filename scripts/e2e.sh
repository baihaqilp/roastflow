#!/usr/bin/env bash
# Runs the browser tests against a throwaway compose stack (own project, ports and database) and always removes it.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PROJECT="${E2E_PROJECT:-roastflow-e2e}"
PORT="${E2E_HTTPS_PORT:-18443}"
ENV_FILE="$(mktemp)"
OWNER_PASSWORD="e2e-$(openssl rand -hex 12)"

cleanup() {
    docker compose -p "$PROJECT" --env-file "$ENV_FILE" -f "$ROOT/compose.yaml" down -v --remove-orphans >/dev/null 2>&1 || true
    rm -f "$ENV_FILE"
}
trap cleanup EXIT

cat > "$ENV_FILE" <<ENV
DB_PASSWORD=$(openssl rand -hex 16)
ROASTFLOW_JWT_SECRET=$(openssl rand -base64 48)
ROASTFLOW_OWNER_USERNAME=owner
ROASTFLOW_OWNER_PASSWORD=$OWNER_PASSWORD
ROASTFLOW_SITE_ADDRESS=localhost
HTTPS_PORT=$PORT
DB_HOST_PORT=${E2E_DB_PORT:-15435}
ENV

docker compose -p "$PROJECT" --env-file "$ENV_FILE" -f "$ROOT/compose.yaml" up -d --build
for _ in $(seq 1 90); do
    curl -skf "https://localhost:$PORT/actuator/health" | grep -q '"status":"UP"' && break
    sleep 2
done
curl -skf "https://localhost:$PORT/actuator/health" | grep -q '"status":"UP"' || { echo "Stack did not become healthy" >&2; exit 1; }

cd "$ROOT/frontend"
E2E_BASE_URL="https://localhost:$PORT" E2E_OWNER_USERNAME=owner E2E_OWNER_PASSWORD="$OWNER_PASSWORD" npx playwright test "$@"
