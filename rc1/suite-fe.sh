#!/bin/bash
# suite-fe.sh [NS...] : compila e roda a suite do frontend na worktree integrada (penpot-rc1); com NS, so eles. SUJO=1 reaproveita a compilacao
R=$HOME/Projects/penpot-rc1
docker run --rm --name rc1-suite --cpus ${CPUS:-5} --memory 5g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$R,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -e SUJO=$SUJO -e NSS="$*" -w /home/penpot/penpot/frontend penpotapp/devenv:latest sudo -EH -u penpot bash -c '
[ -n "$SUJO" ] || clojure -J-Xmx2600m -M:dev:shadow-cljs compile test 2>&1 | tail -4
ls resources/public/js/render-wasm.wasm >/dev/null 2>&1 || { mkdir -p resources/public/js; cp $(dirname $(ls resources/public/js/*/render-wasm.wasm | head -1))/render-wasm.* resources/public/js/; T=1; }
if [ -z "$NSS" ]; then node target/tests/test.js; else for x in $NSS; do node target/tests/test.js --focus $x; done; fi
r=$?; [ -n "$T" ] && rm -f resources/public/js/render-wasm.*; exit $r'
