#!/bin/bash
# lint.sh DIR ARQUIVOS... : clj-kondo e cljfmt nos arquivos dados
d=$1; shift
docker run --rm --cpus 3 --memory 2g --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$d,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) penpotapp/devenv:latest sudo -EH -u penpot bash -lc "cd ~/penpot; for m in common frontend; do f=\$(printf '%s\n' $* | grep ^\$m/ | cut -d/ -f2-); [ -n \"\$f\" ] && (cd \$m; clj-kondo --lint \$f 2>&1 | tail -15; cljfmt check \$f 2>&1 | tail -25); done" 2>&1 | grep -v usermod
