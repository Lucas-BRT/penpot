#!/bin/bash
# fe1.sh N NS... : compila uma vez os testes do frontend da worktree N e roda os namespaces dados; nada fica ligado depois
n=$1; shift; docker stop -t 2 penpot-w$n >/dev/null 2>&1
docker run --rm --name penpot-f$n --cpus ${CPUS:-4} --memory 4500m --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$HOME/Projects/penpot-w$n,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -e NSS="$*" -w /home/penpot/penpot/frontend penpotapp/devenv:latest sudo --preserve-env=NSS -EH -u penpot bash -lc '
cd ~/penpot/frontend; mkdir -p target; [ -d ../common/node_modules ] || (cd ../common; pnpm install >/dev/null 2>&1); [ -d node_modules ] || pnpm install >/dev/null 2>&1
clojure -J-Xmx2600m -M:dev:shadow-cljs compile test > target/comp.log 2>&1 || { tail -40 target/comp.log; exit 1; }
grep -aE -A12 "WARNING" target/comp.log | head -60; grep -a "Build completed" target/comp.log
for x in $NSS; do echo "== $x"; node target/tests/test.js --focus $x > target/f-$x.log 2>&1; grep -aE -A14 "^(FAIL|ERROR) in" target/f-$x.log | head -80; grep -aE "^Ran|failures" target/f-$x.log || tail -20 target/f-$x.log; done'
