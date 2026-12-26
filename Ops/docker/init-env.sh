#!/bin/sh
# Cria o .env com senhas aleatórias. Não mexe em um .env que já existe.
set -eu
cd "$(dirname "$0")"

if [ -e .env ]; then
  echo "Ops/docker/.env já existe; nada foi alterado."
  exit 0
fi

umask 077
secret() { od -An -N"${1:-24}" -tx1 /dev/urandom | tr -d ' \n'; }

while IFS= read -r line; do
  case "$line" in
    *=GENERATE)     echo "${line%GENERATE}$(secret)" ;;
    *=GENERATE_64)  echo "${line%GENERATE_64}$(secret 64)" ;;
    *)              echo "$line" ;;
  esac
done < .env.example > .env
echo "Ops/docker/.env criado. As senhas do administrador, do Grafana e do Jenkins estão nele."
