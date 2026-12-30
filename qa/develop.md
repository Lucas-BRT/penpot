# Mesmo teste unitário nas três versões (qa_modular_test.cljc)
2.20.2 = 85b819a; RC1 = 2.21.0-RC1 (38f74ecc04); develop = 779bb1b15c. Logs: resultados/unit-{qa,rc1,develop}.txt. 22 testes; os 4 controles passam nas três.

| Causa | 2.20.2 | RC1 | develop |
|---|---|---|---|
| G01 nome do token de gap; gap digitado não solta token | falha | falha | falha |
| G02 nome do token textCase | falha | falha | falha |
| G03 token de padding na cópia não vira override | falha | falha | falha |
| G04 troca de variante: nome do token do principal volta no texto recolorido | falha | falha | falha |
| G05 (limitação) troca perde font-size quando os principais diferem | falha | falha | falha |
| G06 token novo no principal vence valor cru do texto | falha | ok | ok |
| G10 sizing de filho em grid | falha | ok | ok |
| G14 token de margem da raiz da cópia some | falha | falha | falha |
| G15 cor da biblioteca marca cópia | falha | ok | ok |
| G16 redefinir tira o fill da raiz da cópia | falha | falha | falha |
| G19 espelhar não sincroniza | falha | ok | ok |
| G20 (limitação) interações não sincronizam | falha | falha | falha |
| G27 (limitação) tamanho interno na troca, sem :fix | ok | ok | ok |
| G28 espelhamento na troca | falha | ok | ok |
| G29 fill interno na troca | falha | ok | ok |
| G36 embrulhar no principal apaga override (caminho real da 2.21) | falha | falha | falha |
| S5-45 slot trocado perde fill quando o principal dele muda | falha | falha | falha |
