#!/usr/bin/env bash
# End-to-end tests of FCD-studio (Playwright, MIT): a fresh FCD-studio with the test basis, the route S1 to S11, then away.
# Runs everything in containers; needs only Docker with Compose.
set -euo pipefail
cd "$(dirname "$0")/.."
project=fcd-studio-e2e
compose() { docker compose -p "$project" --env-file versie.env -f docker-compose.yml -f ci/compose.ephemeral.yml "$@"; }
cleanup() { compose down -v --remove-orphans >/dev/null 2>&1 || true; }
trap cleanup EXIT
cleanup
compose up -d --build --wait
docker build -q -t fcd/studio-e2e e2e >/dev/null
docker run --rm --network "${project}_default" -e BASE_URL=http://studio-frontend:8080 fcd/studio-e2e
