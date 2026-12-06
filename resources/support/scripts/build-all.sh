#!/bin/bash
# Builds all microservices (root aggregator POM).
# Usage: resources/support/scripts/build-all.sh [--tests]   (without --tests the unit tests are skipped)
set -euo pipefail
source "$(dirname "$0")/env.sh"

MVN_ARGS=(-B clean package)
if [ "${1:-}" != "--tests" ]; then
  MVN_ARGS+=(-DskipTests)
fi

echo "==> JAVA_HOME=${JAVA_HOME}"
cd "${ROOT_DIR}"
"${MVN}" "${MVN_ARGS[@]}"

echo "==> built jars"
for service in "${ALL_SERVICES[@]}"; do
  jar="$(service_jar "${service}")"
  printf '  %-30s %s\n' "${service}" "${jar:-MISSING}"
done
