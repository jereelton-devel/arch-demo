#!/bin/bash
# Build de todos os microsservicos (POM agregador da raiz).
# Uso: resources/support/scripts/build-all.sh [--tests]   (sem --tests os testes unitarios sao pulados)
set -euo pipefail
source "$(dirname "$0")/env.sh"

MVN_ARGS=(-B clean package)
if [ "${1:-}" != "--tests" ]; then
  MVN_ARGS+=(-DskipTests)
fi

echo "==> JAVA_HOME=${JAVA_HOME}"
cd "${ROOT_DIR}"
"${MVN}" "${MVN_ARGS[@]}"

echo "==> jars gerados"
for service in "${ALL_SERVICES[@]}"; do
  jar="$(service_jar "${service}")"
  printf '  %-30s %s\n' "${service}" "${jar:-AUSENTE}"
done
