#!/usr/bin/env bash
# All tests of FCD-studio, in containers: unit tests of the backend (in its image build), of the frontend
# (in its image build), and end to end (ci/e2e.sh). Exits non-zero when one fails.
set -euo pipefail
cd "$(dirname "$0")/.."
set -a; . ./versie.env; set +a
echo "== backend: unit tests (image build)"
docker build -q -f src/backend/Dockerfile --build-arg APP_VERSION="$STUDIO_BACKEND_VERSION" -t "fcd/studio-backend:$STUDIO_BACKEND_VERSION" . >/dev/null
echo "== frontend: unit tests (image build)"
docker build -q -t "fcd/studio-frontend:$STUDIO_FRONTEND_VERSION" src/frontend >/dev/null
echo "== end to end (Playwright)"
ci/e2e.sh
echo "== alles groen"
