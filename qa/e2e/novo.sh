#!/bin/bash
# novo.sh PORTA [FILAS] : suite de interface inteira num frontend, 4 filas que pegam o proximo grupo livre; saidas em novo-PORTA-*.txt
# grupos do mais demorado ao mais curto; U34-U36 no mesmo grupo dividem as recargas
cd "$(dirname "$0")"; p=$1; rm -f novo-$p-*.txt
cat > .grupos-$p <<'G'
U34 U35 U36
U37 U02 U30
U07 U07b U07c
U06 U06b U20
U14 U15 K15c
U13 U11 U18
U31 U23 U22
U01 U26 U09
U08 U05 U21
U16 U16b U25
U10 U32 K03
U03 U27 K01b
U33 U38 U39
V01 V02
V03 V04
V05 V06 U40
V07 V08
V09
V10 V11
V12
V13 V14
G
cat -n .grupos-$p | xargs -P ${2:-4} -L 1 bash -c 'n=$1; shift; ./r.sh '$p' "$@" > novo-'$p'-$n.txt 2>&1' _
rm .grupos-$p; cat novo-$p-*.txt | grep -v ^QA | sort -V
