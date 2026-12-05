#!/bin/bash
# Sobe a plataforma local: discovery -> router -> sistemas externos simulados -> servicos de aplicacao,
# e espera todos registrarem no Eureka. Pre-requisitos: infraestrutura docker no ar e build feito (build-all.sh).
# Pids e logs: resources/support/.run/ (logs/<servico>.out).
set -euo pipefail
source "$(dirname "$0")/env.sh"

if [ ! -x "${JAVA_BIN}" ]; then
  echo "ERRO: java nao encontrado em ${JAVA_BIN} (ajuste JAVA_HOME)" >&2
  exit 1
fi

start_service() {
  local service="$1" jar
  if is_running "${service}"; then
    echo "  ${service} ja esta rodando (pid $(cat "$(pid_file "${service}")"))"
    return
  fi
  jar="$(service_jar "${service}")"
  if [ -z "${jar}" ]; then
    echo "ERRO: jar de ${service} nao encontrado; rode build-all.sh" >&2
    exit 1
  fi
  echo "  iniciando ${service}"
  # shellcheck disable=SC2086
  nohup "${JAVA_BIN}" ${JAVA_OPTS} -jar "${jar}" > "${LOG_DIR}/${service}.out" 2>&1 &
  echo $! > "$(pid_file "${service}")"
}

wait_http() {
  local label="$1" url="$2" auth="${3:-}" deadline=$((SECONDS + START_TIMEOUT))
  until curl -s -o /dev/null ${auth:+-u "${auth}"} "${url}"; do
    if [ ${SECONDS} -ge ${deadline} ]; then
      echo "ERRO: timeout aguardando ${label} (${url})" >&2
      exit 1
    fi
    sleep 2
  done
  echo "  ${label} respondendo"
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
        echo "ERRO: ${service} encerrou; veja ${LOG_DIR}/${service}.out" >&2
        exit 1
      fi
      if [ ${SECONDS} -ge ${deadline} ]; then
        echo "ERRO: timeout aguardando ${app} no Eureka" >&2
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

echo "==> sistemas externos simulados"
for service in "${EXTERNAL_SERVICES[@]}"; do
  start_service "${service}"
done

echo "==> servicos de aplicacao"
for service in "${APP_SERVICES[@]}"; do
  start_service "${service}"
done

echo "==> aguardando registro no Eureka"
wait_eureka cinegate-router "${APP_SERVICES[@]}"

echo "==> aguardando o ROUTER atualizar o registro (ribbon/eureka ~15s)"
sleep 15
echo "OK - plataforma no ar em ${ROUTER_URL}"
