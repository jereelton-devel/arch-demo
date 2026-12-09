#!/bin/bash
# Shows the local processes (pids from start-all.sh), the frontend containers, the instances UP in Eureka and the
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
for app in cinegate-app:${APP_PORT:-4200} cine-demo:${CINE_DEMO_PORT:-4300} bank-demo:${BANK_DEMO_PORT:-4400}; do
  name="${app%%:*}"
  state="$(docker inspect -f '{{.State.Status}} {{if .State.Health}}{{.State.Health.Status}}{{end}}' "${name}" 2>/dev/null)"
  if [ -n "${state}" ]; then
    printf '  %-30s container %s http://localhost:%s\n' "${name}" "${state% }" "${app##*:}"
  else
    printf '  %-30s stopped (start-app.sh)\n' "${name}"
  fi
done

echo "==> Eureka (${EUREKA_URL})"
up="$(eureka_apps_up)"
if [ -z "${up}" ]; then
  echo "  unavailable or no instances"
else
  sed 's/^/  UP /' <<< "${up}"
fi

echo "==> docker"
docker compose -f "${COMPOSE_FILE}" ps 2>/dev/null || echo "  docker compose unavailable"
