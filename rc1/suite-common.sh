#!/bin/bash
# suite-common.sh [args do kaocha] : suite JVM do common na worktree integrada
R=$HOME/Projects/penpot-rc1
docker run --rm --name rc1-common --cpus ${CPUS:-4} --memory 3g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$R,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common penpotapp/devenv:latest sudo -EH -u penpot clojure -J-Xmx1500m -M:dev:test "$@"
