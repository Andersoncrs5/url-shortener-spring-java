#!/bin/sh
# Um changefeed por tabela, cada um no tópico de mesmo nome. Criados antes das tabelas, para que as linhas iniciais
# (papéis, administrador) também cheguem ao lado de leitura: changefeed não copia o que já existia.
set -eu

SERVER=http://ticdc:8300
TABLES="api_key_permissions api_keys permissions roles url_access_rule url_redirect_rules url_tag_links url_tags urls user_roles users"

echo "Aguardando o TiCDC..."
until EXISTING=$(/cdc cli changefeed list --server="$SERVER" 2>/dev/null); do sleep 2; done

# Colunas que não podem sair do banco de escrita. O hash da senha da URL fica: a leitura confere a senha com ele.
hidden() {
  case "$1" in
    users)    echo "'!password_hash', '!refresh_token'" ;;
    api_keys) echo "'!key_hash'" ;;
  esac
}

for TABLE in $TABLES; do
  ID="sync-url-shortener-$(echo "$TABLE" | tr '_' '-')"
  if echo "$EXISTING" | grep -q "\"$ID\""; then
    echo "$ID já existe"
    continue
  fi

  cat > /tmp/changefeed.toml <<EOF
[filter]
rules = ["url_shortener.$TABLE"]

[sink]
protocol = "canal-json"
# Mesma linha, mesma partição: a ordem das mudanças dela se mantém.
dispatchers = [{ matcher = ["*.*"], partition = "index-value" }]
EOF
  HIDDEN=$(hidden "$TABLE")
  if [ -n "$HIDDEN" ]; then
    echo "column-selectors = [{ matcher = ['url_shortener.$TABLE'], columns = ['*', $HIDDEN] }]" >> /tmp/changefeed.toml
  fi

  /cdc cli changefeed create --server="$SERVER" --changefeed-id="$ID" --config=/tmp/changefeed.toml --no-confirm \
    --sink-uri="kafka://redpanda:9092/$TABLE?partition-num=6&max-message-bytes=1048588"
done
echo "Changefeeds prontos."
