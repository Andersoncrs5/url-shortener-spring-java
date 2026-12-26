#!/bin/sh
# Roda depois do Flyway: precisa das tabelas. Repetir é seguro e cobre as tabelas criadas por migrações novas.
set -eu
export MYSQL_PWD="$TIDB_ROOT_PASSWORD"
sql() { mysql -h tidb-server -P 4000 -u root -N -s -e "$1"; }

# Só as tabelas dos painéis de negócio. users, urls, url_access_rule e api_keys guardam hash de senha ou de chave.
sql "GRANT SELECT ON url_shortener.outbox_events TO 'grafana'@'%';
     GRANT SELECT ON url_shortener_notify.notifications TO 'grafana'@'%';
     CREATE OR REPLACE SQL SECURITY DEFINER VIEW url_shortener.report_urls AS
       SELECT id, user_id, status, access_type, domain, created_at FROM url_shortener.urls;
     CREATE OR REPLACE SQL SECURITY DEFINER VIEW url_shortener.report_users AS
       SELECT id, active, email_verified, created_at FROM url_shortener.users;
     GRANT SELECT ON url_shortener.report_urls TO 'grafana'@'%';
     GRANT SELECT ON url_shortener.report_users TO 'grafana'@'%';"

echo "Aguardando o TiFlash..."
until [ "$(sql "SELECT COUNT(*) FROM information_schema.cluster_info WHERE type = 'tiflash'")" -gt 0 ]; do sleep 2; done

pending="SELECT COUNT(*) FROM information_schema.tables t LEFT JOIN information_schema.tiflash_replica r
           ON r.table_schema = t.table_schema AND r.table_name = t.table_name
         WHERE t.table_schema = 'url_shortener' AND t.table_type = 'BASE TABLE' AND COALESCE(r.available, 0) = 0"
sql "ALTER DATABASE url_shortener SET TIFLASH REPLICA 1"
echo "Copiando as tabelas para o TiFlash..."
until [ "$(sql "$pending")" -eq 0 ]; do sleep 2; done
echo "Todas as tabelas de url_shortener têm réplica no TiFlash."
