#!/bin/bash
# Spec 016 (R13): um usuario MySQL por servico, com acesso so ao proprio banco (o root fica para administracao).
# Usuario = nome do banco (cinegate_<servico>); senha de demonstracao = <usuario>_pwd (mesmos defaults dos
# application.properties: DB_USERNAME / DB_PASSWORD de cada servico).
#
# Executado pelo MySQL apenas com volume vazio, depois do 00-cinegate.sh. E idempotente: para criar os usuarios num
# volume que ja existe (sem recarregar os seeds), rode a partir da raiz do repositorio:
#   docker exec cinegate-mysql bash /docker-entrypoint-initdb.d/01-cinegate-users.sh
set -euo pipefail

mysql_root() {
  mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" "$@"
}

for db in $(mysql_root -N -e "SHOW DATABASES LIKE 'cinegate\\_%'"); do
  echo "[cinegate] usuario ${db} (acesso so a ${db})"
  mysql_root -e "CREATE USER IF NOT EXISTS '${db}'@'%' IDENTIFIED WITH mysql_native_password BY '${db}_pwd';
                 GRANT ALL PRIVILEGES ON \`${db}\`.* TO '${db}'@'%';"
done
mysql_root -e "FLUSH PRIVILEGES;"
