#!/bin/bash
# gerativa.sh DIR PARTE TOTAL [VAR...] : testes gerativos do common (402), fatia PARTE de TOTAL, ou so as VARs (ns/nome). Mostra cada teste na hora; log /dev/shm/ger-<dir>-<parte>.log
D=$1 P=$2 T=$3; shift 3; N=$(basename $D); C=common/target/ger-$P.edn; cd $D; mkdir -p common/target
V="$*"; [ -n "$V" ] || V=$(grep -rnF 'deftest ^:generative' common/test | sed -E 's#^common/test/([^:]*)\.cljc:[0-9]+:.*generative ([^ ]+).*#\1/\2#; s#^common_tests/logic/([a-z_]+)/#common-tests.logic.\1/#' | awk -F/ '{gsub("_","-",$1); print $1"/"$2}' | awk -v p=$P -v t=$T 'NR%t==p%t')
echo "$V" | tr ' ' '\n' | grep -c .
echo "#kaocha/v1 {:tests [{:id :generative :test-paths [\"test\"] :focus [$(echo $V)]}] :kaocha/reporter [kaocha.report/documentation] :randomize? false}" | sed -E 's/:focus \[([^]]*)\]/:focus [\1]/' > $C
docker run --rm --name ger-$N-$P --cpus ${CPUS:-1.5} --memory 2600m --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ --mount source=$D,type=bind,target=/home/penpot/penpot -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common penpotapp/devenv:latest sudo -EH -u penpot env PENPOT_GEN_SEED=${SEED:-20261230} ${NUM:+PENPOT_GEN_NUM=$NUM} clojure -J-Xmx1500m -M:dev:test --config-file target/ger-$P.edn 2>&1 | sed -u 's/\x1b\[[0-9;]*m//g' > /dev/shm/ger-$N-$P.log
grep -E "FAIL$|ERROR$" /dev/shm/ger-$N-$P.log; tail -1 /dev/shm/ger-$N-$P.log
