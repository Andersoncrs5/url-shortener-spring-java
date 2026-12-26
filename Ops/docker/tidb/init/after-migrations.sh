#!/bin/sh
# Roda depois do Flyway: precisa das tabelas. Repetir é seguro e cobre as tabelas criadas por migrações novas.
set -eu
export MYSQL_PWD="$TIDB_ROOT_PASSWORD"
sql() { mysql -h tidb-server -P 4000 -u root -N -s -e "$1"; }

echo "Aguardando as tabelas..."
until [ "$(sql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'url_shortener' AND table_name IN ('urls', 'users')" 2>/dev/null)" = 2 ]; do sleep 3; done

# Só as colunas dos painéis de negócio: as mesmas tabelas guardam hash de senha e dados pessoais.
sql "GRANT SELECT (id, status, access_type, created_at) ON url_shortener.urls TO 'grafana'@'%';
     GRANT SELECT (id, active, created_at) ON url_shortener.users TO 'grafana'@'%';"

echo "Aguardando o TiFlash..."
until [ "$(sql "SELECT COUNT(*) FROM information_schema.cluster_info WHERE type = 'tiflash'")" -gt 0 ]; do sleep 2; done

pending="SELECT COUNT(*) FROM information_schema.tables t LEFT JOIN information_schema.tiflash_replica r
           ON r.table_schema = t.table_schema AND r.table_name = t.table_name
         WHERE t.table_schema = 'url_shortener' AND t.table_type = 'BASE TABLE' AND COALESCE(r.available, 0) = 0"
sql "ALTER DATABASE url_shortener SET TIFLASH REPLICA 1"
echo "Copiando as tabelas para o TiFlash..."
until [ "$(sql "$pending")" -eq 0 ]; do sleep 2; done
echo "Todas as tabelas de url_shortener têm réplica no TiFlash."
