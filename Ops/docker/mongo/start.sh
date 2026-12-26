#!/bin/bash
# Replica set com autenticação exige uma chave comum aos membros, lida de um arquivo só do mongodb.
set -eu
echo "$MONGO_REPLICA_KEY" > /tmp/replica.key
chmod 400 /tmp/replica.key
chown mongodb:mongodb /tmp/replica.key
exec docker-entrypoint.sh mongod --replSet rs0 --bind_ip_all --keyFile /tmp/replica.key --wiredTigerCacheSizeGB "${MONGO_CACHE_GB:-0.5}"
