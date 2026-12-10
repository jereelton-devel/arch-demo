#!/bin/bash
# Configuration shared by the CineGate local run scripts.
# Usage: source "$(dirname "$0")/env.sh" (the scripts do it themselves). Every variable can be overridden.

SCRIPTS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPTS_DIR}/../../.." && pwd)"
PLATFORM_DIR="${ROOT_DIR}/platform"
# Third-party systems simulated outside the platform (specs 042 and 044): one folder per third party
# (simulators/cinema, simulators/bank) with its system and its site; no cinegate name, no Eureka, no ROUTER
SIMULATORS_DIR="${ROOT_DIR}/simulators"
RUN_DIR="${RUN_DIR:-${ROOT_DIR}/resources/support/.run}"
LOG_DIR="${RUN_DIR}/logs"
COMPOSE_FILE="${ROOT_DIR}/resources/support/docker/docker-compose.yml"

export JAVA_HOME="${JAVA_HOME:-${HOME}/.jdk/jdk1.8.0_212}"
JAVA_BIN="${JAVA_HOME}/bin/java"
MVN="${MVN:-${ROOT_DIR}/mvnw}"

# Heap limited per JVM: there are 15 processes; without a limit the machine runs out of memory and the kernel kills processes.
JAVA_OPTS="${JAVA_OPTS:--Xms64m -Xmx256m -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC}"

# Network (spec 039): only the ROUTER (the entry point) listens on every interface; the other services and the discovery
# listen only on this machine and register in Eureka with this address, so nobody on the network reaches a service
# without the ROUTER. CINEGATE_BIND_ADDRESS=0.0.0.0 opens them again (on purpose, e.g. to debug from another machine).
CINEGATE_BIND_ADDRESS="${CINEGATE_BIND_ADDRESS:-127.0.0.1}"
PUBLIC_SERVICES=(cinegate-router)

# JVM options of a service: JAVA_OPTS plus the listen address (not for the public services). "ipAddress" in camel
# case: the Eureka client of Finchley reads this exact name when it builds the health URL of a fixed-port service.
service_java_opts() {
  local service="$1" public
  for public in "${PUBLIC_SERVICES[@]}"; do
    if [ "${service}" = "${public}" ]; then
      echo "${JAVA_OPTS}"
      return
    fi
  done
  if [ "${CINEGATE_BIND_ADDRESS}" = "0.0.0.0" ]; then
    echo "${JAVA_OPTS}"
  else
    echo "${JAVA_OPTS} -Dserver.address=${CINEGATE_BIND_ADDRESS} -Deureka.instance.ipAddress=${CINEGATE_BIND_ADDRESS}"
  fi
}

# Eureka (same demo defaults as the application.properties)
EUREKA_USERNAME="${EUREKA_USERNAME:-cinegate}"
EUREKA_PASSWORD="${EUREKA_PASSWORD:-1234567890-1111-2222-3411111-000001}"
EUREKA_URL="${EUREKA_URL:-http://localhost:33000}"
ROUTER_URL="${ROUTER_URL:-http://localhost:33001}"

# Platform infrastructure (starts first, in this order)
INFRA_SERVICES=(cinegate-discovery cinegate-router)

# Simulated external systems: fixed port, outside Eureka and the ROUTER (the cinema of the partner and, spec 042, the
# bank of the customer)
EXTERNAL_SERVICES=(partner-simulator bank-simulator)

# Application services (register in Eureka with a random port)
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
  cinegate-shortener
)

ALL_SERVICES=("${INFRA_SERVICES[@]}" "${EXTERNAL_SERVICES[@]}" "${APP_SERVICES[@]}")

# Maximum wait (s) for the Eureka registration and for the processes to stop
START_TIMEOUT="${START_TIMEOUT:-240}"
STOP_TIMEOUT="${STOP_TIMEOUT:-60}"

# Returns the executable jar of a service, in platform/<service> or simulators/<third party>/<service> (ignores
# *.jar.original)
service_jar() {
  # "|| true": the service is in only one of the folders (ls fails on the others, and pipefail would stop the caller)
  { ls "${PLATFORM_DIR}/$1/target/"*.jar "${SIMULATORS_DIR}/"*"/$1/target/"*.jar 2>/dev/null || true; } \
    | grep -v '\.original$' | head -n 1
}

# Name registered in Eureka (spring.application.name) = directory name in upper case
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

# List of applications UP in Eureka (one per line)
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
