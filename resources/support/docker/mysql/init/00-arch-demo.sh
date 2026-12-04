#!/bin/bash
# Cria um banco por servico e carrega o database.sql de cada um (executado apenas com volume vazio).
set -euo pipefail

declare -A DATABASES=(
  [service-authorizator]=arch_demo_authorizator
  [service-router]=arch_demo_router
  [service-rules]=arch_demo_rules
  [service-postal-code]=arch_demo_postal_code
  [service-users]=arch_demo_users
  [service-user-addresses]=arch_demo_user_addresses
  [service-mailer]=arch_demo_mailer
  [service-partner-simulator]=arch_demo_partner_simulator
  [service-partner-integration]=arch_demo_partner_integration
  [service-order]=arch_demo_order
  [service-payment]=arch_demo_payment
  [service-invoice]=arch_demo_invoice
)

for service in "${!DATABASES[@]}"; do
  db="${DATABASES[$service]}"
  echo "[arch-demo] criando banco ${db}"
  mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "CREATE DATABASE IF NOT EXISTS \`${db}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
  seed="/seed/${service}/src/main/resources/database.sql"
  if [ -f "${seed}" ]; then
    echo "[arch-demo] carregando ${seed}"
    mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" "${db}" < "${seed}"
  fi
done
