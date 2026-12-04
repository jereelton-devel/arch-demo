#!/bin/bash
# Mostra os processos locais (pids de start-all.sh), as instancias UP no Eureka e a infraestrutura docker.
set -uo pipefail
source "$(dirname "$0")/env.sh"

echo "==> processos"
for service in "${ALL_SERVICES[@]}"; do
  if is_running "${service}"; then
    printf '  %-30s RODANDO (pid %s)\n' "${service}" "$(cat "$(pid_file "${service}")")"
  else
    printf '  %-30s parado\n' "${service}"
  fi
done

echo "==> Eureka (${EUREKA_URL})"
up="$(eureka_apps_up)"
if [ -z "${up}" ]; then
  echo "  indisponivel ou sem instancias"
else
  sed 's/^/  UP /' <<< "${up}"
fi

echo "==> docker"
docker compose -f "${COMPOSE_FILE}" ps 2>/dev/null || echo "  docker compose indisponivel"
