#!/bin/sh
# FuelFinder - entrypoint do GraphHopper.
#
# 1. Baixa o mapa so na primeira subida (para .part e depois renomeia, entao
#    um download interrompido nunca e confundido com um completo).
# 2. Guarda o grafo numa pasta com o nome do mapa e o hash do config.yml:
#    mudou a configuracao, a proxima subida reimporta sozinha.
# 3. Entrega para o graphhopper.sh da imagem (so flags: argumento solto
#    faz o script da imagem entrar em loop).
set -eu

CONFIG=/opt/fuelfinder/config.yml
OSM_URL="${GRAPHHOPPER_OSM_URL:?defina GRAPHHOPPER_OSM_URL}"
OSM_FILE="/data/osm/$(basename "$OSM_URL")"
CONFIG_HASH="$(md5sum "$CONFIG" | cut -c1-8)"
GRAPH_DIR="/data/graph-cache/$(basename "$OSM_FILE" .osm.pbf)-$CONFIG_HASH"

if [ ! -d "$GRAPH_DIR" ] && [ ! -s "$OSM_FILE" ]; then
  mkdir -p /data/osm

  # O MD5 vem antes do mapa: se ele falhar, nada de baixar o mapa a toa
  # (com restart: unless-stopped isso viraria um loop de downloads).
  expected=""
  if [ -n "${GRAPHHOPPER_OSM_MD5_URL:-}" ]; then
    md5_file="$(wget -qO- "$GRAPHHOPPER_OSM_MD5_URL")" || {
      echo "Nao foi possivel baixar o MD5: $GRAPHHOPPER_OSM_MD5_URL" >&2
      exit 1
    }
    expected="${md5_file%% *}"

    if [ -z "$expected" ]; then
      echo "Arquivo MD5 vazio: $GRAPHHOPPER_OSM_MD5_URL" >&2
      exit 1
    fi
  fi

  echo "Baixando o mapa (so na primeira vez): $OSM_URL"
  wget -nv -O "$OSM_FILE.part" "$OSM_URL"

  if [ -n "$expected" ]; then
    actual="$(md5sum "$OSM_FILE.part" | cut -d' ' -f1)"

    if [ "$expected" != "$actual" ]; then
      echo "MD5 do mapa nao confere; download descartado." >&2
      rm -f "$OSM_FILE.part"
      exit 1
    fi
  fi

  mv "$OSM_FILE.part" "$OSM_FILE"
fi

echo "Grafo em $GRAPH_DIR"
exec ./graphhopper.sh -c "$CONFIG" -i "$OSM_FILE" -o "$GRAPH_DIR" --host 0.0.0.0
