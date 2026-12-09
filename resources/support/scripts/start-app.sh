#!/bin/bash
# Builds and starts the frontends in containers (nginx, docker compose profile "app"):
#   cinegate-app - customer app (Flutter web, spec 014) at http://localhost:${APP_PORT} (default 4200, the origin
#                  allowed by the ROUTER CORS and the one of the verification e-mail link);
#   cine-demo    - simulated partner Cine Demo (Angular, spec 034) at http://localhost:${CINE_DEMO_PORT} (default 4300,
#                  the origin allowed by the simulator CORS and the one of the card checkoutUrl);
#   bank-demo    - simulated bank of the customer Banco Demo (Angular, spec 042) at http://localhost:${BANK_DEMO_PORT}
#                  (default 4400, the origin allowed by the BANK-SIMULATOR CORS).
# The builds run inside the images (Dockerfile of each app): no Flutter nor Node needed on the host. Requires Docker
# and the platform up (start-all.sh).
# Usage: start-app.sh [--no-build|--stop] [cinegate-app|cine-demo|bank-demo]   (no app name = all)
# The --dart-define values of the customer app (API_BASE_URL, APP_ACCESS_CODE, APP_CLIENT_ID, APP_CLIENT_SECRET,
# APP_RULES_CODE) are build arguments taken from the environment when set; otherwise its demonstration defaults.
set -euo pipefail
source "$(dirname "$0")/env.sh"

APP_PORT="${APP_PORT:-4200}"
CINE_DEMO_PORT="${CINE_DEMO_PORT:-4300}"
BANK_DEMO_PORT="${BANK_DEMO_PORT:-4400}"
export APP_PORT CINE_DEMO_PORT BANK_DEMO_PORT
COMPOSE=(docker compose -f "${ROOT_DIR}/resources/support/docker/docker-compose.yml" --profile app)

mode=start
apps=()
for arg in "$@"; do
  case "${arg}" in
    --stop) mode=stop ;;
    --no-build) mode=no-build ;;
    cinegate-app|cine-demo|bank-demo) apps+=("${arg}") ;;
    *) echo "usage: $0 [--no-build|--stop] [cinegate-app|cine-demo|bank-demo]" >&2; exit 2 ;;
  esac
done
[ ${#apps[@]} -eq 0 ] && apps=(cinegate-app cine-demo bank-demo)

port_of() {
  case "$1" in
    cine-demo) echo "${CINE_DEMO_PORT}" ;;
    bank-demo) echo "${BANK_DEMO_PORT}" ;;
    *) echo "${APP_PORT}" ;;
  esac
}

if [ "${mode}" = "stop" ]; then
  for app in "${apps[@]}"; do
    if [ -n "$(docker ps -aq -f "name=^${app}$")" ]; then
      "${COMPOSE[@]}" rm -sf "${app}" > /dev/null 2>&1 && echo "  ${app} stopped"
    fi
  done
  exit 0
fi

for app in "${apps[@]}"; do
  if [ "${mode}" != "no-build" ]; then
    echo "  building ${app} (inside the image; the first build downloads the base images)"
    "${COMPOSE[@]}" build "${app}" > "${LOG_DIR}/${app}-build.out" 2>&1 || {
      echo "ERROR: build failed; see ${LOG_DIR}/${app}-build.out" >&2
      exit 1
    }
  fi
  port="$(port_of "${app}")"
  echo "  starting ${app} at http://localhost:${port}"
  "${COMPOSE[@]}" up -d --no-build "${app}" > "${LOG_DIR}/${app}.out" 2>&1 || {
    echo "ERROR: the container did not start; see ${LOG_DIR}/${app}.out" >&2
    exit 1
  }
  ok=
  for _ in $(seq 1 30); do
    if curl -fs -o /dev/null "http://localhost:${port}/healthz"; then ok=1; break; fi
    sleep 0.5
  done
  if [ -z "${ok}" ]; then
    echo "ERROR: ${app} did not answer; see docker logs ${app}" >&2
    exit 1
  fi
  echo "OK - ${app} at http://localhost:${port} (container ${app})"
done
