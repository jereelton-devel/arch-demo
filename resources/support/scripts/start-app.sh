#!/bin/bash
# Builds and serves the customer app (Flutter web, spec 014) at http://localhost:${APP_PORT} (default 4200, the
# origin allowed by the ROUTER CORS and the one of the verification e-mail link). Requires Flutter (FLUTTER_HOME,
# default ~/flutter) and the platform up (start-all.sh). Options: --no-build (serve the last build), --stop.
# Built without the service worker (--pwa-strategy=none), so a new build is seen on reload.
# The --dart-define values (API_BASE_URL, APP_ACCESS_CODE, APP_CLIENT_ID, APP_CLIENT_SECRET, APP_RULES_CODE) are
# passed on when set in the environment; otherwise the app uses its demonstration defaults.
set -euo pipefail
source "$(dirname "$0")/env.sh"

APP_DIR="${ROOT_DIR}/frontend/cinegate-app"
APP_PORT="${APP_PORT:-4200}"
FLUTTER_HOME="${FLUTTER_HOME:-${HOME}/flutter}"
SERVICE=cinegate-app

if [ "${1:-}" = "--stop" ]; then
  if is_running "${SERVICE}"; then
    kill "$(cat "$(pid_file "${SERVICE}")")" && echo "  ${SERVICE} stopped"
  fi
  rm -f "$(pid_file "${SERVICE}")"
  exit 0
fi

if is_running "${SERVICE}"; then
  echo "  ${SERVICE} is already running (pid $(cat "$(pid_file "${SERVICE}")")); use --stop first to rebuild"
  exit 0
fi

if [ "${1:-}" != "--no-build" ]; then
  if [ ! -x "${FLUTTER_HOME}/bin/flutter" ]; then
    echo "ERROR: flutter not found at ${FLUTTER_HOME}/bin (set FLUTTER_HOME)" >&2
    exit 1
  fi
  defines=()
  for name in API_BASE_URL APP_ACCESS_CODE APP_CLIENT_ID APP_CLIENT_SECRET APP_RULES_CODE; do
    if [ -n "${!name:-}" ]; then defines+=("--dart-define=${name}=${!name}"); fi
  done
  echo "  building ${SERVICE} (flutter build web)"
  (cd "${APP_DIR}" && "${FLUTTER_HOME}/bin/flutter" build web --release --pwa-strategy=none ${defines[@]+"${defines[@]}"}) \
    > "${LOG_DIR}/${SERVICE}-build.out" 2>&1 || {
    echo "ERROR: build failed; see ${LOG_DIR}/${SERVICE}-build.out" >&2
    exit 1
  }
fi

echo "  starting ${SERVICE} at http://localhost:${APP_PORT}"
nohup python3 "${SCRIPTS_DIR}/serve-web.py" "${APP_DIR}/build/web" "${APP_PORT}" > "${LOG_DIR}/${SERVICE}.out" 2>&1 &
echo $! > "$(pid_file "${SERVICE}")"
for _ in $(seq 1 20); do
  if curl -fs -o /dev/null "http://localhost:${APP_PORT}/"; then
    echo "OK - customer app at http://localhost:${APP_PORT}"
    exit 0
  fi
  sleep 0.5
done
echo "ERROR: the app did not answer; see ${LOG_DIR}/${SERVICE}.out" >&2
exit 1
