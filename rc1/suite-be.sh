#!/bin/bash
# suite-be.sh DIR [args do kaocha] : suite do servidor, com banco e fila descartaveis (rede propria, dados em RAM)
D=$1; shift; N=rc1-be-$$; docker network create $N >/dev/null
trap "docker rm -f $N-pg $N-vk >/dev/null 2>&1; docker network rm $N >/dev/null" EXIT
docker run -d --rm --name $N-pg --network $N --network-alias postgres --tmpfs /var/lib/postgresql/data -e POSTGRES_USER=penpot -e POSTGRES_PASSWORD=penpot -e POSTGRES_DB=penpot_test -e POSTGRES_INITDB_ARGS=--data-checksums postgres:15 -c fsync=off >/dev/null
docker run -d --rm --name $N-vk --network $N --network-alias valkey valkey/valkey:8.1 valkey-server --save "" >/dev/null; sleep 5
docker run --rm --network $N --cpus ${CPUS:-2} --memory 4g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$D,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/backend penpotapp/devenv:latest sudo -EH -u penpot env PENPOT_FLAGS=enable-backend-asserts PENPOT_TEST_DATABASE_USERNAME=penpot PENPOT_TEST_DATABASE_PASSWORD=penpot clojure -J-Xmx2500m -M:dev:test "$@"
