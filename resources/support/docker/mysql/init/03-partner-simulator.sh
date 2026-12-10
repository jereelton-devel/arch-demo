#!/bin/bash
# Spec 044: database and user of the PARTNER-SIMULATOR (the simulated system of the cinema, outside the platform, so
# without the cinegate_ prefix; until spec 044 it was cinegate_partner_simulator). Tables: created by the service
# (ddl-auto=update); reference DDL in simulators/cinema/partner-simulator/src/main/resources/database.sql.
#
# Idempotent. On an existing volume, from the repository root:
#   docker exec -i cinegate-mysql bash < resources/support/docker/mysql/init/03-partner-simulator.sh
# Moving the data of the old database: see simulators/cinema/partner-simulator/README.md ("Dados").
set -euo pipefail

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "
  CREATE DATABASE IF NOT EXISTS \`partner_simulator\` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
  CREATE USER IF NOT EXISTS 'partner_simulator'@'%' IDENTIFIED WITH mysql_native_password BY 'partner_simulator_pwd';
  GRANT ALL PRIVILEGES ON \`partner_simulator\`.* TO 'partner_simulator'@'%';
  FLUSH PRIVILEGES;"
echo "[partner-simulator] database and user partner_simulator"
