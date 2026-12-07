#!/bin/bash
# Builds and starts the customer app (Flutter web, spec 014) in a container (nginx, docker compose profile "app")
# at http://localhost:${APP_PORT} (default 4200, the origin allowed by the ROUTER CORS and the one of the verification
# e-mail link). The Flutter build runs inside the image (Dockerfile in frontend/cinegate-app): no Flutter needed on the
# host. Requires Docker and the platform up (start-all.sh). Options: --no-build (start the last image), --stop.
# The --dart-define values (API_BASE_URL, APP_ACCESS_CODE, APP_CLIENT_ID, APP_CLIENT_SECRET, APP_RULES_CODE) are
# build arguments taken from the environment when set; otherwise the app uses its demonstration defaults.
set -euo pipefail
source "$(dirname "$0")/env.sh"

APP_PORT="${APP_PORT:-4200}"
SERVICE=cinegate-app
COMPOSE=(docker compose -f "${ROOT_DIR}/resources/support/docker/docker-compose.yml" --profile app)
export APP_PORT

if [ "${1:-}" = "--stop" ]; then
  if [ -n "$(docker ps -aq -f "name=^${SERVICE}$")" ]; then
    "${COMPOSE[@]}" rm -sf "${SERVICE}" > /dev/null 2>&1 && echo "  ${SERVICE} stopped"
  fi
  exit 0
fi

if [ "${1:-}" != "--no-build" ]; then
  echo "  building ${SERVICE} (flutter build web inside the image; the first build downloads the Flutter image)"
  "${COMPOSE[@]}" build "${SERVICE}" > "${LOG_DIR}/${SERVICE}-build.out" 2>&1 || {
    echo "ERROR: build failed; see ${LOG_DIR}/${SERVICE}-build.out" >&2
    exit 1
  }
fi

echo "  starting ${SERVICE} at http://localhost:${APP_PORT}"
"${COMPOSE[@]}" up -d --no-build "${SERVICE}" > "${LOG_DIR}/${SERVICE}.out" 2>&1 || {
  echo "ERROR: the container did not start; see ${LOG_DIR}/${SERVICE}.out" >&2
  exit 1
}
for _ in $(seq 1 30); do
  if curl -fs -o /dev/null "http://localhost:${APP_PORT}/healthz"; then
    echo "OK - customer app at http://localhost:${APP_PORT} (container ${SERVICE})"
    exit 0
  fi
  sleep 0.5
done
echo "ERROR: the app did not answer; see docker logs ${SERVICE}" >&2
exit 1
