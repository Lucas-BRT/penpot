#!/bin/bash
# rapido.sh VERSAO : refaz so o programa principal do frontend (sem wasm, plugins e mcp, reaproveitados do bundle anterior) e o backend, em paralelo.
# WASM=1 refaz tambem o render-wasm. PARTES="frontend backend"
R=$HOME/Projects/penpot-rc1; v=$1; P=${PARTES:-frontend backend}; L=${LOGS:-/tmp}
fe(){ docker run --rm --name rc1-frontend --cpus ${CPUS:-6} --memory 5g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$R,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -e V=$v -e WASM=$WASM -e JAVA_OPTS="-Xmx3g -Xms50m" -w /home/penpot/penpot/frontend penpotapp/devenv:latest sudo -EH -u penpot bash -c '
set -ex; export BUILD_DATE=$(date -R) BUILD_TS=$(date +%s) VERSION=$V; export VERSION_TAG=$V-$BUILD_TS PENPOT_VERSIONED_ASSETS=true NODE_ENV=production
export PENPOT_MAIN_OUTPUT_DIR=resources/public/js/$VERSION_TAG; export PENPOT_WORKER_OUTPUT_DIR=$PENPOT_MAIN_OUTPUT_DIR/worker PENPOT_WORKER_ASSET_PATH=/js/$VERSION_TAG/worker
old=$(ls -d resources/public/js/*/ | head -1); mkdir -p target/wasm $PENPOT_MAIN_OUTPUT_DIR; cp $old/render-wasm.* target/wasm/; cp $old/worker/render.js target/wasm/worker-render.js; rm -rf $old
if [ -n "$WASM" ]; then (cd ../render-wasm && ./build frontend); else cp target/wasm/render-wasm.* $PENPOT_MAIN_OUTPUT_DIR/; mkdir -p $PENPOT_WORKER_OUTPUT_DIR; cp target/wasm/worker-render.js $PENPOT_WORKER_OUTPUT_DIR/render.js; fi
pnpm run build:app:main; pnpm run build:app:libs; pnpm run build:app:assets
for f in main.js main-workspace.js libs.js render-wasm.js render-wasm.wasm worker/main.js worker/render.js worker/token-libs.js; do [ -s $PENPOT_MAIN_OUTPUT_DIR/$f ] || { echo FALTA $f; exit 1; }; done' || return 1
 rsync -a --delete --exclude /plugins --exclude /version.txt $R/frontend/resources/public/ $R/bundles/frontend/; echo $v > $R/bundles/frontend/version.txt; }
be(){ MEM=3500m CPUS=3 JAVA_OPTS="-Xmx2g" VERSAO=$v SRC=$R $HOME/Projects/penpot-local/rc1/bundle.sh backend; }
a=; b=; for p in $P; do case $p in frontend) (time fe) > $L/b-fe.log 2>&1 & a=$!;; backend) (time be) > $L/b-be.log 2>&1 & b=$!;; esac; done
ra=0; rb=0; [ -n "$a" ] && { wait $a; ra=$?; }; [ -n "$b" ] && { wait $b; rb=$?; }; echo "frontend $ra backend $rb"; for f in $P; do tail -n 4 $L/b-${f:0:1}e.log; done; [ $ra$rb = 00 ] && $HOME/Projects/penpot-local/rc1/imagem.sh $v $P
