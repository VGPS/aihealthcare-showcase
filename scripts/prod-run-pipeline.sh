#!/usr/bin/env bash
# prod-run-pipeline.sh — log in to production as the admin and POST one /admin/pipelines/... "Run Now" path.
# Usage: set -a; source <(tr -d '\r' < .env); set +a; bash scripts/prod-run-pipeline.sh /admin/pipelines/fda-ai-devices/refresh
# Reads E2E_ADMIN_PASSWORD (and optional E2E_ADMIN_EMAIL) from the environment. Never prints them.
set -euo pipefail
BASE="https://app.bigskylabs.ai"
PATH_ARG="${1:?pipeline path required}"
EMAIL="${E2E_ADMIN_EMAIL:-wgblackmonall@gmail.com}"
JAR_DIR="$(mktemp -d)"
JAR="$JAR_DIR/cj"
csrf() { grep -o 'name="_csrf"[^>]*value="[^"]*"' | head -1 | sed 's/.*value="//;s/"$//'; }
TOKEN=$(curl -s -c "$JAR" "$BASE/login" | csrf)
curl -s -o /dev/null -b "$JAR" -c "$JAR" \
  --data-urlencode "username=$EMAIL" --data-urlencode "password=$E2E_ADMIN_PASSWORD" \
  --data-urlencode "_csrf=$TOKEN" "$BASE/login"
PAGE=$(curl -s -b "$JAR" -c "$JAR" "$BASE/admin/pipelines")
TOKEN2=$(printf '%s' "$PAGE" | csrf || true)
if [ -z "$TOKEN2" ]; then TOKEN2=$(printf '%s' "$PAGE" | grep -o 'name="_csrf" content="[^"]*"\|name="csrf-token" content="[^"]*"' | head -1 | sed 's/.*content="//;s/"$//' || true); fi
curl -s -w "\nHTTP %{http_code}\n" -b "$JAR" -c "$JAR" -X POST -H "X-CSRF-TOKEN: $TOKEN2" -d "_csrf=$TOKEN2" "$BASE$PATH_ARG"
