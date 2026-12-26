#!/bin/sh
# Cria bancos e usuários. Pode rodar de novo: atualiza as senhas para as do .env.
set -eu

query() { MYSQL_PWD="$1" mysql -h tidb-server -P 4000 -u root -e "SELECT 1" >/dev/null 2>&1; }

echo "Aguardando o TiDB..."
# Na primeira vez o root não tem senha.
while :; do
  if query "$TIDB_ROOT_PASSWORD"; then CURRENT="$TIDB_ROOT_PASSWORD"; break; fi
  if query ""; then CURRENT=""; break; fi
  sleep 2
done

MYSQL_PWD="$CURRENT" mysql -h tidb-server -P 4000 -u root <<SQL
-- O modo acelerado de criar índices exige dezenas de GB livres; sem eles a primeira migração falha.
SET GLOBAL tidb_enable_dist_task = OFF;
SET GLOBAL tidb_ddl_enable_fast_reorg = OFF;
CREATE DATABASE IF NOT EXISTS url_shortener CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
CREATE DATABASE IF NOT EXISTS url_shortener_notify CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;

CREATE USER IF NOT EXISTS 'write_api'@'%';
ALTER USER 'write_api'@'%' IDENTIFIED BY '$TIDB_WRITE_PASSWORD';
GRANT ALL PRIVILEGES ON url_shortener.* TO 'write_api'@'%';

CREATE USER IF NOT EXISTS 'notify_api'@'%';
ALTER USER 'notify_api'@'%' IDENTIFIED BY '$TIDB_NOTIFY_PASSWORD';
GRANT ALL PRIVILEGES ON url_shortener_notify.* TO 'notify_api'@'%';

-- O Grafana só lê as colunas liberadas em after-migrations.sh.
CREATE USER IF NOT EXISTS 'grafana'@'%';
ALTER USER 'grafana'@'%' IDENTIFIED BY '$TIDB_GRAFANA_PASSWORD';

ALTER USER 'root'@'%' IDENTIFIED BY '$TIDB_ROOT_PASSWORD';
SQL
echo "Bancos e usuários prontos."
