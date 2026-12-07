#!/bin/bash
# Stops the customer app (start-app.sh) and the services started by start-all.sh (reverse order). Sends SIGTERM, waits up to STOP_TIMEOUT
# seconds (default 60) and then sends SIGKILL to the remaining ones. Does not stop the docker infrastructure.
set -uo pipefail
source "$(dirname "$0")/env.sh"

# customer app (start-app.sh), if running
"$(dirname "$0")/start-app.sh" --stop

pids=()
for ((i = ${#ALL_SERVICES[@]} - 1; i >= 0; i--)); do
  service="${ALL_SERVICES[$i]}"
  pf="$(pid_file "${service}")"
  if is_running "${service}"; then
    pid="$(cat "${pf}")"
    echo "  stopping ${service} (pid ${pid})"
    kill "${pid}" 2>/dev/null
    pids+=("${pid}")
  fi
  rm -f "${pf}"
done

deadline=$((SECONDS + STOP_TIMEOUT))
for pid in "${pids[@]}"; do
  while kill -0 "${pid}" 2>/dev/null; do
    if [ ${SECONDS} -ge ${deadline} ]; then
      echo "  pid ${pid} did not stop within ${STOP_TIMEOUT}s; SIGKILL"
      kill -9 "${pid}" 2>/dev/null
      break
    fi
    sleep 1
  done
done

echo "OK - services stopped (infrastructure: docker compose -f ${COMPOSE_FILE} down)"
