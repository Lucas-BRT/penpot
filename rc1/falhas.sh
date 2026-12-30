#!/bin/bash
# falhas.sh DIR NS... : como parcial.sh, mas so as falhas, resumidas; log inteiro em $LOG
d=$1; shift; f=; for n in "$@"; do f="$f --focus $n"; done; L=${LOG:-/dev/shm/falhas.log}
docker run --rm --cpus 4 --memory 3g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$d,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common penpotapp/devenv:latest sudo -EH -u penpot clojure -J-Xmx1500m -M:dev:test $f 2>&1 | sed 's/\x1b\[[0-9;]*m//g' > $L
grep -E -A14 "^(FAIL|ERROR) in|rror compiling|Syntax error" $L | grep -v "^ *kaocha\|^ *\.\.\.$" | cut -c1-330 | head -${MAX:-120}; tail -1 $L
