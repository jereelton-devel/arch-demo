#!/bin/bash
# Starts the local platform: discovery -> router -> simulated external systems -> application services,
# and waits for all of them to register in Eureka. Prerequisites: docker infrastructure up and build done (build-all.sh).
# Pids and logs: resources/support/.run/ (logs/<service>.out).
set -euo pipefail
source "$(dirname "$0")/env.sh"

if [ ! -x "${JAVA_BIN}" ]; then
  echo "ERROR: java not found at ${JAVA_BIN} (set JAVA_HOME)" >&2
  exit 1
fi

start_service() {
  local service="$1" jar
  if is_running "${service}"; then
    echo "  ${service} is already running (pid $(cat "$(pid_file "${service}")"))"
    return
  fi
  jar="$(service_jar "${service}")"
  if [ -z "${jar}" ]; then
    echo "ERROR: jar of ${service} not found; run build-all.sh" >&2
    exit 1
  fi
  echo "  starting ${service}"
  # shellcheck disable=SC2086
  nohup "${JAVA_BIN}" $(service_java_opts "${service}") -jar "${jar}" > "${LOG_DIR}/${service}.out" 2>&1 &
  echo $! > "$(pid_file "${service}")"
}

wait_http() {
  local label="$1" url="$2" auth="${3:-}" deadline=$((SECONDS + START_TIMEOUT))
  until curl -s -o /dev/null ${auth:+-u "${auth}"} "${url}"; do
    if [ ${SECONDS} -ge ${deadline} ]; then
      echo "ERROR: timeout waiting for ${label} (${url})" >&2
      exit 1
    fi
    sleep 2
  done
  echo "  ${label} responding"
}

wait_eureka() {
  local service app deadline=$((SECONDS + START_TIMEOUT)) up
  for service in "$@"; do
    app="$(service_app_name "${service}")"
    while true; do
      up="$(eureka_apps_up)"
      if grep -qx "${app}" <<< "${up}"; then
        echo "  ${app} UP"
        break
      fi
      if ! is_running "${service}"; then
        echo "ERROR: ${service} exited; see ${LOG_DIR}/${service}.out" >&2
        exit 1
      fi
      if [ ${SECONDS} -ge ${deadline} ]; then
        echo "ERROR: timeout waiting for ${app} in Eureka" >&2
        exit 1
      fi
      sleep 3
    done
  done
}

echo "==> CINEGATE-DISCOVERY"
start_service cinegate-discovery
wait_http "CINEGATE-DISCOVERY" "${EUREKA_URL}/eureka/apps" "${EUREKA_USERNAME}:${EUREKA_PASSWORD}"

echo "==> CINEGATE-ROUTER"
start_service cinegate-router

echo "==> simulated external systems"
for service in "${EXTERNAL_SERVICES[@]}"; do
  start_service "${service}"
done

echo "==> application services"
for service in "${APP_SERVICES[@]}"; do
  start_service "${service}"
done

echo "==> waiting for the Eureka registration"
wait_eureka cinegate-router "${APP_SERVICES[@]}"

echo "==> waiting for the ROUTER to refresh the registry (ribbon/eureka ~15s)"
sleep 15
echo "OK - platform up at ${ROUTER_URL}"
