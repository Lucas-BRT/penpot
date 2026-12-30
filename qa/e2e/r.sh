#!/bin/bash
# r.sh PORTA IDs... : roda parte da suite de interface, saida curta
cd "$(dirname "$0")"; p=$1; shift; timeout 280 uv run -q --no-project --with playwright --with pillow python -I -u interface.py $p "$@" 2>&1 | grep -E "^(U|K|V|QA|playwright)" | cut -c1-560
