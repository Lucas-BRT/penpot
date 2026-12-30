#!/bin/bash
# tudo.sh : suite de interface inteira nos dois frontends, 2 filas; saidas em interface-PORTA.txt
cd "$(dirname "$0")"; rm -f interface-*.txt
A="U01 U03 U05 U06 U06b U07 U07b U07c U08 U09 U10 U11 U13"; B="U14 U15 U16 U16b U18 U20 U21 U22 U23 U25"
for p in 9002 9001; do (for i in $A; do echo $i; done | xargs -n 7 ./r.sh $p > interface-$p-a.txt 2>&1 & for i in $B; do echo $i; done | xargs -n 5 ./r.sh $p > interface-$p-b.txt 2>&1 & wait); done
cat interface-9002-?.txt > interface-oficial.txt; cat interface-9001-?.txt > interface-nosso.txt; echo terminou
