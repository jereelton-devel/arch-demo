#!/bin/bash
# Shows the local processes (pids from start-all.sh), the customer app container, the instances UP in Eureka and the
# docker infrastructure.
set -uo pipefail
source "$(dirname "$0")/env.sh"

echo "==> processes"
for service in "${ALL_SERVICES[@]}"; do
  if is_running "${service}"; then
    printf '  %-30s RUNNING (pid %s)\n' "${service}" "$(cat "$(pid_file "${service}")")"
  else
    printf '  %-30s stopped\n' "${service}"
  fi
done
app_state="$(docker inspect -f '{{.State.Status}} {{if .State.Health}}{{.State.Health.Status}}{{end}}' cinegate-app 2>/dev/null)"
if [ -n "${app_state}" ]; then
  printf '  %-30s container %s http://localhost:%s\n' "cinegate-app" "${app_state% }" "${APP_PORT:-4200}"
else
  printf '  %-30s stopped (start-app.sh)\n' "cinegate-app"
fi

echo "==> Eureka (${EUREKA_URL})"
up="$(eureka_apps_up)"
if [ -z "${up}" ]; then
  echo "  unavailable or no instances"
else
  sed 's/^/  UP /' <<< "${up}"
fi

echo "==> docker"
docker compose -f "${COMPOSE_FILE}" ps 2>/dev/null || echo "  docker compose unavailable"
