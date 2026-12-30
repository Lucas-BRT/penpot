#!/bin/bash
# parcial.sh DIR NS... : roda namespaces do common na JVM, num conteiner que some no fim
d=$1; shift; f=; for n in "$@"; do f="$f --focus $n"; done
docker run --rm --cpus 4 --memory 3g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$d,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common penpotapp/devenv:latest sudo -EH -u penpot clojure -J-Xmx1500m -M:dev:test $f 2>&1 | grep -v "^\[(" | tail -40 | cut -c1-400
