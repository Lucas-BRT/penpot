#!/bin/bash
# unit.sh penpot-qa|penpot-develop [alvo] : roda testes de common no conteiner devenv
docker run --rm --cpus 3 --memory 5g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$HOME/Projects/$1,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common penpotapp/devenv:latest sudo -EH -u penpot clojure -J-Xmx2g -M:dev:test --focus ${2:-common-tests.logic.qa-modular-test}
