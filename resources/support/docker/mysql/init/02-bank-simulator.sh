#!/bin/bash
# Spec 042: database and user of the BANK-SIMULATOR (the simulated bank of the customer, outside the platform, so
# without the cinegate_ prefix). Tables: created by the service (ddl-auto=update); reference DDL in
# simulators/bank/bank-simulator/src/main/resources/database.sql.
#
# Idempotent. On an existing volume, from the repository root:
#   docker exec -i cinegate-mysql bash < resources/support/docker/mysql/init/02-bank-simulator.sh
set -euo pipefail

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "
  CREATE DATABASE IF NOT EXISTS \`bank_simulator\` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
  CREATE USER IF NOT EXISTS 'bank_simulator'@'%' IDENTIFIED WITH mysql_native_password BY 'bank_simulator_pwd';
  GRANT ALL PRIVILEGES ON \`bank_simulator\`.* TO 'bank_simulator'@'%';
  FLUSH PRIVILEGES;"
echo "[bank-simulator] database and user bank_simulator"
