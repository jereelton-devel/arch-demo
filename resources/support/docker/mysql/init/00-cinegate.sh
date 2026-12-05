#!/bin/bash
# Cria um banco por servico e carrega o database.sql de cada um (executado apenas com volume vazio).
set -euo pipefail

declare -A DATABASES=(
  [cinegate-authorizator]=cinegate_authorizator
  [cinegate-router]=cinegate_router
  [cinegate-rules]=cinegate_rules
  [cinegate-postal-code]=cinegate_postal_code
  [cinegate-users]=cinegate_users
  [cinegate-user-addresses]=cinegate_user_addresses
  [cinegate-mailer]=cinegate_mailer
  [cinegate-partner-simulator]=cinegate_partner_simulator
  [cinegate-partner-integration]=cinegate_partner_integration
  [cinegate-order]=cinegate_order
  [cinegate-payment]=cinegate_payment
  [cinegate-invoice]=cinegate_invoice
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
