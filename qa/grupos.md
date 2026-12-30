# Rascunho de causas (falhas da rodada 1) — A VERIFICAR
G01 nome do token de gap não sincroniza; valor digitado não solta o token; enviar ao principal perde: S0-02 S12-07 S2-030 S2-068 S2-071 S3-067
G02 nome dos tokens textCase/textDecoration não sincroniza: S2-034 S2-035
G03 token de padding/margem/gap/tipografia/caixa/decoração aplicado na cópia não vira override e se perde: S3-033..039 S4-13 S4-14 S4-31 S4-33
G04 trocar variante perde cor/tamanho de texto quando há token: S4-03 04 05 06 10 11, S2-079 080
G05 trocar variante perde tamanho de fonte se as variantes têm tamanhos diferentes: S4-08
G06 token posto depois no principal apaga ajuste cru de texto na cópia: S3-043 044
G07 dois tokens de mesmo valor na mesma peça: só um atualiza: S2-057 060 061
G08 token de margem não chega a peças de outras páginas: S2-063 S7-H7
G09 mudança de token não refaz o layout em outras páginas: S2-064 S2-066 S7-C7
G10 filhos de grid não sincronizam dimensionamento/margem/alinhamento/absoluto: S1-098 099 100 S7-F7 F8 F9 F10
G11 principal de flex para grid: ordem dos filhos nas cópias: S1-104 S6D-11 S6D-12 S7-F15
G12 min/max ignorado com "ajustar ao conteúdo": S7-D3 D4 D7 D8
G13 min/max/margem da raiz do principal não chegam às cópias (intencional?): S1-101 S7-D9 S7-D10
G14 token de margem da raiz da cópia some quando o principal muda: S2-075 S7-H8
G15 mudar cor/tipografia da biblioteca marca cópias como alteradas e bloqueia herança: S3-047 048 049 050 (S8-04 S8-06)
G16 "redefinir" tira o preencher da cópia: S3-060 S7-H19
G17 grupos grossos de override (não texto): S3-002 003 004 005 007 009 010 012 013 015 030; F-19 (contorno)
G18 grupos grossos de override em texto: S3-019 021 022 023 024 025
G19 espelhar não sincroniza: S1-086 S1-106 S1-107
G20 interações não sincronizam: S1-095 F-15 F-16
G21 trocar de página logo após editar cancela a sincronização; estrutura fica inválida: S1-111 S6D-10
G22 renomear token pela API não acompanha: S2-047 048
G23 renomear pela interface quebra o mesmo nome em outro conjunto: S2-050
G24 token.value pela API não propaga (corrige ao recarregar?): S2-052
G25 apagar token não passa a valer o de outro conjunto até recarregar: S2-054 055
G26 applyToken repetido remove / peça de página fechada falha calada: S0-03 S2-076
G27 trocar variante perde tamanho: S4-22 34 36 (posição do Penpot?)
G28 trocar variante perde espelhamento: S4-24 35
G29 trocar variante perde fill/margem/absoluto de peça interna: S4-25 26 27
G30 variantes aninhadas: S4-50 (13933), S4-51 (8266)
G31 nome de variante repetido/corrigido deixa inválida: S4-64
G32 addVariant e transformInVariant com principal em outra página: S4-71 S6D-16
G33 library.components só lista a primeira variante: S4-75
G34 trocar peça (swap) perde nome/tamanho (API) e token/oculto (interface): S5-11 12 14 15
G35 componente dentro dele mesmo é aceito: S5D-02..08 11 12
G36 agrupar/envolver camadas no principal apaga textos e trocas das cópias: S6-29 30 S6D-01..06
G37 altura 60 x 61.5 entre cópia de nível 3 e principal: S2-005 029 037 038 051 070 086
G38 a esclarecer: S2-015 (token em x), S5-45/46 (preenche 120 x 224), S6-45 (instanciar apagado), S9-14, S9-27 (duplicar página)
