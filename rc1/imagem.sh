#!/bin/bash
# imagem.sh ETIQUETA PARTE... : gera penpot-local/PARTE:ETIQUETA (partes: frontend backend exporter mcp)
cd ~/Projects/penpot-rc1; t=$1; shift; d=~/Projects/penpot-local/rc1
for p in "$@"; do DOCKER_BUILDKIT=1 docker build -q --target $p -t penpot-local/$p:$t -f $d/Dockerfile . && echo "ok $p:$t"; done
