#!/bin/sh
# Mantém o node_modules do container igual ao package-lock.json.
#
# O node_modules fica num volume nomeado (docker-compose). O Docker só copia o node_modules
# da imagem para o volume na primeira vez que o volume é criado. Depois disso, uma
# dependência nova no lock nunca chegava ao container, nem com --build
# (BUG-001: "Module not found: Can't resolve 'lucide-react'").
#
# Aqui guardamos o hash do lock dentro do próprio node_modules. Se o lock mudou (git pull,
# merge de PR) ou o volume é antigo e não tem o hash, reinstala antes de subir o servidor.
set -e

STAMP=node_modules/.package-lock.sha256
WANT=$(sha256sum package-lock.json | cut -d' ' -f1)
HAVE=$(cat "$STAMP" 2>/dev/null || true)

if [ "$WANT" != "$HAVE" ]; then
  echo "[deps] package-lock.json mudou (ou o volume é antigo): reinstalando dependências..."
  # node_modules é o ponto de montagem do volume: apaga o conteúdo, não a pasta
  find node_modules -mindepth 1 -maxdepth 1 -exec rm -rf {} +
  npm ci --no-audit --no-fund
  echo "$WANT" > "$STAMP"
  echo "[deps] dependências atualizadas."
else
  echo "[deps] dependências em dia com o package-lock.json."
fi

exec "$@"
