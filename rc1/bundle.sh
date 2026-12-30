#!/bin/bash
# bundle.sh MODULO : igual a "manage.sh build-MODULO-bundle", sem mexer no git config global
cd "${SRC:-$HOME/Projects/penpot-rc1}"; m=$1; v=${VERSAO:-$(git describe --tags --match "*.*.*")}
docker run --rm --name rc1-$m --cpus ${CPUS:-6} --memory ${MEM:-6g} --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$PWD,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -e BUILD_WASM=${BUILD_WASM:-yes} -e JAVA_OPTS="${JAVA_OPTS:--Xmx3g -Xms50m}" -w /home/penpot/penpot/$m penpotapp/devenv:latest sudo -EH -u penpot ./scripts/build $v || exit 1
mkdir -p bundles; rm -rf bundles/$m
case $m in frontend|backend) mv $m/target/dist bundles/$m;; exporter) mv exporter/target bundles/$m;; mcp) mv mcp/dist bundles/$m;; esac
echo $v > bundles/$m/version.txt
