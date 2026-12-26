#!/bin/sh
# Cria um Secret por consumidor, cada um só com o que ele usa, a partir de Ops/docker/.env.
#   ../docker/init-env.sh && ./create-secrets.sh
set -eu
cd "$(dirname "$0")"
ENV_FILE="${ENV_FILE:-../docker/.env}"
[ -r "$ENV_FILE" ] || { echo "Falta $ENV_FILE. Rode Ops/docker/init-env.sh."; exit 1; }

value() { sed -n "s/^$1=//p" "$ENV_FILE" | tail -n 1; }

# secret <namespace> <nome> CHAVE=valor...: pela entrada padrão, para os valores não aparecerem na lista de processos.
secret() {
  namespace=$1; name=$2; shift 2
  {
    printf 'apiVersion: v1\nkind: Secret\nmetadata:\n  name: %s\n  namespace: %s\nstringData:\n' "$name" "$namespace"
    for pair in "$@"; do printf "  %s: '%s'\n" "${pair%%=*}" "$(printf '%s' "${pair#*=}" | sed "s/'/''/g")"; done
  } | kubectl apply --server-side --force-conflicts -f -
}

kubectl apply --server-side -f namespaces.yaml
APP=url-shortener

secret $APP write-api \
  JWT_SECRET="$(value JWT_SECRET)" \
  SUPER_ADMIN_NAME="$(value SUPER_ADMIN_NAME)" \
  SUPER_ADMIN_EMAIL="$(value SUPER_ADMIN_EMAIL)" \
  SUPER_ADMIN_PASSWORD="$(value SUPER_ADMIN_PASSWORD)" \
  DB_USERNAME=write_api \
  DB_PASSWORD="$(value TIDB_WRITE_PASSWORD)" \
  SPRING_DATA_REDIS_PASSWORD="$(value DRAGONFLY_PASSWORD)"

secret $APP read-api \
  JWT_SECRET="$(value JWT_SECRET)" \
  MONGODB_URI="mongodb://read_api:$(value MONGO_READ_PASSWORD)@mongodb:27017,mongodb2:27017/url_shortener?replicaSet=rs0" \
  SPRING_DATA_REDIS_PASSWORD="$(value DRAGONFLY_PASSWORD)"

secret $APP notify-api \
  DB_USERNAME=notify_api \
  DB_PASSWORD="$(value TIDB_NOTIFY_PASSWORD)"

secret $APP database-setup \
  TIDB_ROOT_PASSWORD="$(value TIDB_ROOT_PASSWORD)" \
  TIDB_WRITE_PASSWORD="$(value TIDB_WRITE_PASSWORD)" \
  TIDB_NOTIFY_PASSWORD="$(value TIDB_NOTIFY_PASSWORD)" \
  TIDB_GRAFANA_PASSWORD="$(value TIDB_GRAFANA_PASSWORD)" \
  MONGO_ROOT_PASSWORD="$(value MONGO_ROOT_PASSWORD)" \
  MONGO_READ_PASSWORD="$(value MONGO_READ_PASSWORD)" \
  MONGO_MONITOR_PASSWORD="$(value MONGO_MONITOR_PASSWORD)"

secret $APP mongodb \
  MONGO_INITDB_ROOT_USERNAME=root \
  MONGO_INITDB_ROOT_PASSWORD="$(value MONGO_ROOT_PASSWORD)" \
  MONGO_REPLICA_KEY="$(value MONGO_REPLICA_KEY)"

secret $APP mongodb-exporter \
  MONGODB_USER=monitor \
  MONGODB_PASSWORD="$(value MONGO_MONITOR_PASSWORD)"

secret $APP dragonfly \
  DFLY_requirepass="$(value DRAGONFLY_PASSWORD)"

secret $APP grafana \
  GF_SECURITY_ADMIN_USER="$(value GRAFANA_ADMIN_USER)" \
  GF_SECURITY_ADMIN_PASSWORD="$(value GRAFANA_ADMIN_PASSWORD)" \
  TIDB_GRAFANA_PASSWORD="$(value TIDB_GRAFANA_PASSWORD)" \
  ALERT_EMAIL="$(value ALERT_EMAIL)"

if [ "${1:-}" = "--ci" ]; then
  kubectl apply --server-side -f ci/namespace.yaml
  secret url-shortener-ci jenkins \
    JENKINS_ADMIN_USER="$(value JENKINS_ADMIN_USER)" \
    JENKINS_ADMIN_PASSWORD="$(value JENKINS_ADMIN_PASSWORD)" \
    JENKINS_DEVELOPER_PASSWORD="$(value JENKINS_DEVELOPER_PASSWORD)" \
    JENKINS_VIEWER_PASSWORD="$(value JENKINS_VIEWER_PASSWORD)" \
    JENKINS_METRICS_PASSWORD="$(value JENKINS_METRICS_PASSWORD)"
fi
