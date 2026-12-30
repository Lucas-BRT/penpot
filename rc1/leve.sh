#!/bin/bash
# leve.sh : limita os conteineres de desenvolvimento a 2 nucleos cada
docker update --cpus ${1:-2} $(docker ps --format '{{.Names}}' | grep -E '^penpot-w[0-9]') 
