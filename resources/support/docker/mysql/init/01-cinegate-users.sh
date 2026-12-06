#!/bin/bash
# Spec 016 (R13): one MySQL user per service, with access only to its own database (root is for administration).
# User = database name (cinegate_<service>); demo password = <user>_pwd (same defaults as each service
# application.properties: DB_USERNAME / DB_PASSWORD).
#
# Run by MySQL only on an empty volume, after 00-cinegate.sh. It is idempotent: to create the users on an
# existing volume (without reloading the seeds), run from the repository root:
#   docker exec cinegate-mysql bash /docker-entrypoint-initdb.d/01-cinegate-users.sh
set -euo pipefail

mysql_root() {
  mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" "$@"
}

for db in $(mysql_root -N -e "SHOW DATABASES LIKE 'cinegate\\_%'"); do
  echo "[cinegate] user ${db} (access only to ${db})"
  mysql_root -e "CREATE USER IF NOT EXISTS '${db}'@'%' IDENTIFIED WITH mysql_native_password BY '${db}_pwd';
                 GRANT ALL PRIVILEGES ON \`${db}\`.* TO '${db}'@'%';"
done
mysql_root -e "FLUSH PRIVILEGES;"
