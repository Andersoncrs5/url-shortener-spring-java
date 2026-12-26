#!/bin/bash
# Monta o replica set e cria os usuários. Pode rodar de novo.
set -eu
mongo() { mongosh --quiet --host mongodb -u root -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin --eval "$1"; }

until mongo 'db.adminCommand("ping")' >/dev/null 2>&1; do sleep 2; done

# O segundo membro é cópia, sem voto: se ele cair, o primeiro continua aceitando gravação.
mongo '
  try { rs.status() } catch (e) {
    rs.initiate({ _id: "rs0", members: [
      { _id: 0, host: "mongodb:27017", priority: 1 },
      { _id: 1, host: "mongodb2:27017", priority: 0, votes: 0 }
    ] })
  }'
until [ "$(mongo 'db.hello().isWritablePrimary')" = "true" ]; do sleep 1; done

mongo '
  function user(database, name, password, roles) {
    const target = db.getSiblingDB(database);
    if (target.getUser(name)) target.updateUser(name, { pwd: password, roles });
    else target.createUser({ user: name, pwd: password, roles });
  }
  user("url_shortener", "read_api", process.env.MONGO_READ_PASSWORD, [{ role: "readWrite", db: "url_shortener" }]);
  user("admin", "monitor", process.env.MONGO_MONITOR_PASSWORD, [{ role: "clusterMonitor", db: "admin" }, { role: "read", db: "local" }]);
' >/dev/null
echo "MongoDB pronto."
