#!/bin/bash
# dev.sh N [comando]: ambiente de desenvolvimento da worktree ~/Projects/penpot-wN (contêiner penpot-wN, compiladores sempre ligados)
#   dev.sh 1 liga            sobe o contêiner com o REPL do common; o compilador do frontend liga sozinho no primeiro "fe"
#   (enquanto existir rc1/.bateria o compilador do frontend fica desligado, para sobrar memória ao navegador)
#   dev.sh 1 desliga
#   dev.sh 1 fe [NS...]      testes do frontend já compilados (espera a compilação acabar); sem NS roda todos
#   dev.sh 1 common NS...    recarrega o que mudou e roda os testes desses namespaces do common na JVM
#   dev.sh 1 sh "comando"    comando livre dentro do contêiner, na raiz do repositório
n=$1; c=penpot-w$n; W=$HOME/Projects/penpot-w$n; op=$2; shift 2
dx(){ docker exec -u penpot $c bash -lc "cd ~/penpot; $1"; }
case $op in
liga) docker run -d --rm --name $c --cpus ${CPUS:-2} --memory ${MEM:-6g} --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$W,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot penpotapp/devenv:latest sudo -EH -u penpot bash -lc '
 mkdir -p frontend/target common/target; [ -d frontend/node_modules ] || (cd frontend && pnpm install) > frontend/target/pnpm.log 2>&1
 (cd common && [ -d node_modules ] || pnpm install > target/pnpm.log 2>&1; clojure -J-Xmx1300m -M:dev -e "(require (quote clojure.core.server)) (clojure.core.server/start-server {:name \"r\" :port 5599 :accept (quote clojure.core.server/repl) :server-daemon false})" > target/repl.log 2>&1) &
 wait' ;;
desliga) docker stop -t 2 $c;;
pausa) dx 'pkill -f "[s]hadow-cljs watch" ; rm -f frontend/target/watch.log; true';;
fe) D=$(dirname "$(readlink -f "$0")"); for i in $(seq 100); do [ -e $D/.bateria ] || break; sleep 5; done; [ -e $D/.bateria ] && { echo "BATERIA EM ANDAMENTO: compilador do frontend indisponivel; siga com outra parte e tente depois"; exit 3; }
 dx 'pgrep -f "[s]hadow-cljs watch" > /dev/null || { cd frontend; mkdir -p target; echo Compiling > target/watch.log; setsid nohup clojure -J-Xmx2600m -M:dev:shadow-cljs watch test >> target/watch.log 2>&1 & }'; sleep 1.5
 dx 'cd frontend; for i in $(seq 480); do l=$(grep -aE "Compiling|Build completed|Build failure" target/watch.log | tail -1); case "$l" in *completed*) break;; *failure*) tail -40 target/watch.log; exit 1;; esac; pgrep -f "[s]hadow-cljs watch" >/dev/null || break; sleep .5; done; pgrep -f "[s]hadow-cljs watch" >/dev/null || { echo "COMPILADOR DESLIGADO (memoria?): o teste usaria codigo velho. Rode de novo."; exit 4; }; grep -a "Build completed" target/watch.log | tail -1; if [ -z "'"$*"'" ]; then node target/tests/test.js; else for x in '"$*"'; do node target/tests/test.js --focus $x > target/f-$x.log 2>&1 & done; wait; for x in '"$*"'; do echo "== $x"; grep -aE -A12 "^(FAIL|ERROR) in" target/f-$x.log; grep -aE "^Ran|failures" target/f-$x.log || tail -20 target/f-$x.log; done; fi' ;;
common) docker exec -i -u penpot $c bash -lc 'cat > /tmp/ct.py; python3 /tmp/ct.py '"$*" <<'P'
import socket,sys,time
ns=sys.argv[1:]; q=' '.join(ns)
code='''(do (require 'clojure.tools.namespace.repl 'clojure.test) (clojure.tools.namespace.repl/set-refresh-dirs "src" "test")
(let [r (clojure.tools.namespace.repl/refresh)] (if (= :ok r) (do NSS (binding [clojure.test/*test-out* *out*] (println "RESUMO" (dissoc (clojure.test/run-tests NSQ) :type)))) (println "NAO RECARREGOU" (ex-message r) (some-> r ex-cause ex-message)))) (println "FI" "M"))'''
code=code.replace('NSS',' '.join("(require '%s)"%n for n in ns)).replace('NSQ',' '.join("'"+n for n in ns))
for _ in range(240):
    try: s=socket.create_connection(('127.0.0.1',5599)); break
    except OSError: time.sleep(.5)
s.sendall(code.encode()+b'\n'); b=b''; s.settimeout(300)
while b'FI M' not in b and b'Execution error' not in b and b'Syntax error' not in b:
    d=s.recv(65536)
    if not d: break
    b+=d
time.sleep(.2); print(b.decode(errors='replace')[-12000:])
P
;;
sh) dx "$*";;
esac
