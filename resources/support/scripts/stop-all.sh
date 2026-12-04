#!/bin/bash
# Encerra os servicos iniciados por start-all.sh (ordem inversa). Envia SIGTERM, espera ate STOP_TIMEOUT
# segundos (padrao 60) e depois envia SIGKILL nos que restarem. Nao para a infraestrutura docker.
set -uo pipefail
source "$(dirname "$0")/env.sh"

pids=()
for ((i = ${#ALL_SERVICES[@]} - 1; i >= 0; i--)); do
  service="${ALL_SERVICES[$i]}"
  pf="$(pid_file "${service}")"
  if is_running "${service}"; then
    pid="$(cat "${pf}")"
    echo "  parando ${service} (pid ${pid})"
    kill "${pid}" 2>/dev/null
    pids+=("${pid}")
  fi
  rm -f "${pf}"
done

deadline=$((SECONDS + STOP_TIMEOUT))
for pid in "${pids[@]}"; do
  while kill -0 "${pid}" 2>/dev/null; do
    if [ ${SECONDS} -ge ${deadline} ]; then
      echo "  pid ${pid} nao encerrou em ${STOP_TIMEOUT}s; SIGKILL"
      kill -9 "${pid}" 2>/dev/null
      break
    fi
    sleep 1
  done
done

echo "OK - servicos encerrados (infraestrutura: docker compose -f ${COMPOSE_FILE} down)"
