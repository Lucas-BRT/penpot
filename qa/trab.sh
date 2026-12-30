#!/bin/bash
# trab.sh e1|e2 : executa lotes de fila.txt ("suite id id ..."); trab.sh v1 : confere lotes de verificar/ ate a fila acabar
cd ~/Projects/penpot-local/qa; export QA_W=$1
if [[ $1 == e* ]]; then
 while l=$(flock fila.lock sh -c 'head -1 fila.txt; sed -i 1d fila.txt') && [ -n "$l" ]; do timeout 1500 python3 -I rodar.py $l; [ $? = 0 ] || echo "PROBLEMA NO LOTE $l"; done; touch fim-$1
else
 while :; do n=$(ls -tr verificar | head -1); if [ -n "$n" ]; then timeout 900 python3 -I rodar.py -v "$n" || { echo "PROBLEMA AO CONFERIR $n"; mkdir -p verificar-erro; mv "verificar/$n" verificar-erro/; }; elif [ -e fim-e1 ] && [ -e fim-e2 ] && [ -e fim-e3 ]; then break; else sleep 2; fi; done
fi; echo "FIM $1 $(date +%T)"
