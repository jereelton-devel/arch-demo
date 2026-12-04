#!/bin/bash
# Cria um banco por servico e carrega o database.sql de cada um (executado apenas com volume vazio).
set -euo pipefail

declare -A DATABASES=(
  [service-authorizator]=cinegate_authorizator
  [service-router]=cinegate_router
  [service-rules]=cinegate_rules
  [service-postal-code]=cinegate_postal_code
  [service-users]=cinegate_users
  [service-user-addresses]=cinegate_user_addresses
  [service-mailer]=cinegate_mailer
  [service-partner-simulator]=cinegate_partner_simulator
  [service-partner-integration]=cinegate_partner_integration
  [service-order]=cinegate_order
  [service-payment]=cinegate_payment
  [service-invoice]=cinegate_invoice
)

for service in "${!DATABASES[@]}"; do
  db="${DATABASES[$service]}"
  echo "[cinegate] criando banco ${db}"
  mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "CREATE DATABASE IF NOT EXISTS \`${db}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
  seed="/seed/${service}/src/main/resources/database.sql"
  if [ -f "${seed}" ]; then
    echo "[cinegate] carregando ${seed}"
    mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" "${db}" < "${seed}"
  fi
done
