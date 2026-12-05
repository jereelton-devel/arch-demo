#!/bin/bash
# Configuracao compartilhada pelos scripts de execucao local do CineGate.
# Uso: source "$(dirname "$0")/env.sh" (os scripts fazem isso sozinhos). Todas as variaveis aceitam override.

SCRIPTS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPTS_DIR}/../../.." && pwd)"
PLATFORM_DIR="${ROOT_DIR}/platform"
RUN_DIR="${RUN_DIR:-${ROOT_DIR}/resources/support/.run}"
LOG_DIR="${RUN_DIR}/logs"
COMPOSE_FILE="${ROOT_DIR}/resources/support/docker/docker-compose.yml"

export JAVA_HOME="${JAVA_HOME:-${HOME}/.jdk/jdk1.8.0_212}"
JAVA_BIN="${JAVA_HOME}/bin/java"
MVN="${MVN:-${ROOT_DIR}/mvnw}"

# Heap limitado por JVM: sao 13 processos; sem limite a maquina fica sem memoria e o kernel mata processos.
JAVA_OPTS="${JAVA_OPTS:--Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC}"

# Eureka (mesmos defaults de demonstracao dos application.properties)
EUREKA_USERNAME="${EUREKA_USERNAME:-cinegate}"
EUREKA_PASSWORD="${EUREKA_PASSWORD:-1234567890-1111-2222-3411111-000001}"
EUREKA_URL="${EUREKA_URL:-http://localhost:33000}"
ROUTER_URL="${ROUTER_URL:-http://localhost:33001}"

# Infraestrutura da plataforma (sobe primeiro, nesta ordem)
INFRA_SERVICES=(cinegate-discovery cinegate-router)

# Sistemas externos simulados: porta fixa, fora do Eureka e do ROUTER
EXTERNAL_SERVICES=(cinegate-partner-simulator)

# Servicos de aplicacao (registram no Eureka com porta aleatoria)
APP_SERVICES=(
  cinegate-authorizator
  cinegate-rules
  cinegate-postal-code
  cinegate-users
  cinegate-user-addresses
  cinegate-mailer
  cinegate-partner-integration
  cinegate-order
  cinegate-payment
  cinegate-invoice
)

ALL_SERVICES=("${INFRA_SERVICES[@]}" "${EXTERNAL_SERVICES[@]}" "${APP_SERVICES[@]}")

# Tempo maximo (s) de espera pelo registro no Eureka e pelo encerramento dos processos
START_TIMEOUT="${START_TIMEOUT:-240}"
STOP_TIMEOUT="${STOP_TIMEOUT:-60}"

# Retorna o jar executavel de um servico (ignora *.jar.original)
service_jar() {
  ls "${PLATFORM_DIR}/$1/target/"*.jar 2>/dev/null | grep -v '\.original$' | head -n 1
}

# Nome registrado no Eureka (spring.application.name) = nome do diretorio em maiusculas
service_app_name() {
  echo "$1" | tr '[:lower:]' '[:upper:]'
}

pid_file() {
  echo "${RUN_DIR}/$1.pid"
}

is_running() {
  local pf
  pf="$(pid_file "$1")"
  [ -f "${pf}" ] && kill -0 "$(cat "${pf}")" 2>/dev/null
}

# Lista de aplicacoes UP no Eureka (uma por linha)
eureka_apps_up() {
  curl -s -u "${EUREKA_USERNAME}:${EUREKA_PASSWORD}" -H 'Accept: application/json' "${EUREKA_URL}/eureka/apps" 2>/dev/null \
    | python3 -c 'import json,sys
try:
    data = json.load(sys.stdin)
except Exception:
    sys.exit(0)
apps = data.get("applications", {}).get("application", [])
for app in apps:
    inst = app.get("instance", [])
    inst = inst if isinstance(inst, list) else [inst]
    if any(i.get("status") == "UP" for i in inst):
        print(app.get("name"))'
}

mkdir -p "${LOG_DIR}"
