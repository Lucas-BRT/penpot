# Verificação adversarial das falhas (G01..G38)

**Como foi feito.** Leitura do código dos casos, dos resultados salvos (`resultados/tudo.json`) e do código-fonte de 2.20.2 (`penpot-qa`, 85b819a) e develop (`penpot-develop`, 779bb1b15c). Eu não executei nada. Onde aparece "unit", o resultado vem de `develop.md` / `resultados/unit-*.txt`, rodados pelo coordenador.

**Vereditos.** BUG = confirmado. LIMITAÇÃO = desenho deliberado ou documentado. SÓ API = só pelo plugin. ERRO DE TESTE = expectativa, montagem ou busca erradas.

**Gravidade.** PERDE = perde ou corrompe trabalho. CALADO = quebra a cascata sem aviso. MANUAL = exige refazer à mão. MENOR.

**Caminhos.** LIB = `common/src/app/common/logic/libraries.cljc`; CTN = `common/.../types/container.cljc`; CTK = `common/.../types/component.cljc`; TOK = `common/.../types/token.cljc`; LAY = `common/.../types/shape/layout.cljc`; WS = `frontend/src/app/main/data/workspace`; DEV: = mesmo caminho em develop.

**Cobertura.** Conferido por script: toda falha fora de S8-*, S10 e F-* está em algum grupo.

## Correções a outros registros

1. **`develop.md`, G06 "falha em develop": erro do teste unitário.** `with-text-copy` faz `(merge (ctt/change-text {...} "Save") {:type :text ...})`. `change-text` devolve o *conteúdo* (nó root com `:children`), não a forma, então o texto fica sem `:content`. `text-attr` não altera nada, nenhum override é marcado e o token é herdado corretamente. Refazer com `(update :content txt/change-text "Save")`, como em `test_helpers/variants.cljc:82`. G02 usa o mesmo helper, mas a conclusão dele se mantém pela leitura do código.
2. **G36 em develop: o unit não decide.** Ele chama `propagate-component-changes`; o caminho real de develop passa por `generate-main-propagation` (DEV:LIB:2992). Ver G36.
3. **S9-26 passou sem provar nada.** Duplicar página mantém os ids das formas (`tela` == `tela2` no ctx salvo). `q.s(id)` devolve a primeira página que tem o id, ou seja, a original. O caso nunca olhou a página duplicada. O mesmo defeito causa S9-27.

---

## G01 token de gap — BUG, CALADO
- **Causa:** TOK:441 `shape-attr->token-attrs*` não tem ramo para `:layout-gap` e devolve nil. Por isso `generate-update-tokens` (LIB:1912) nunca copia o nome, e `generate-unapply-tokens` (`logic/shapes.cljc:29`) não solta o token quando se digita um gap (S2-071). S3-067 (enviar ao principal) usa o mesmo mapa.
- **Develop:** presente. TOK é idêntico; unit falha nos dois testes.
- **Contorno:** reaplicar o token de gap nas cópias; soltar o token antes de digitar.

## G02 textCase/textDecoration — BUG, CALADO
- **Causa:** `sync-attrs` (CTK:48-134) não tem `:text-transform` nem `:text-decoration`, então o nome do token nunca é visitado. O valor chega (vai em `:content`); mudanças seguintes do token não.
- **Develop:** presente (mesma lacuna em `sync-attrs`; unit falha).

## G03 token aplicado na cópia não vira override — BUG, PERDE
- **Causa:** `get-token-groups` (CTN:611) converte p1-p4, m1-m4, gaps, tipografia, caixa e decoração em chaves sem grupo de sincronização, então nada é marcado. O valor é escrito com `:ignore-touched true`; a próxima sincronização desfaz.
- **Develop:** dividido. Tipografia/caixa/decoração parecem corrigidas (DEV:CTN `token-attr->text-groups`). Padding/margem/gap presentes (unit falha no padding).
- **Contorno:** digitar antes um valor cru e só depois aplicar o token.

## G04 troca de variante e texto com token — BUG, PERDE
- **Causa:** `update-attrs-on-switch` (LIB:2495) leva o `:content`, mas `:content` não corresponde a nenhum token. O texto novo fica com o nome do token do principal, e a propagação logo após a troca (`WS/libraries.cljs:1177`) escreve por cima do override. S4-03/10 perdem só o nome; os demais perdem também o valor.
- **Develop:** o nome errado continua (unit falha). Perda de valor: indeterminada.

## G05 (S4-08) tamanho de fonte com variantes diferentes — LIMITAÇÃO, MANUAL
- **Evidência:** regra escrita no código: se as duas variantes não têm o mesmo valor no atributo, o override não é levado ("The bg of Copy now is blue (we ignore the override)", em `update-attrs-on-switch`; mesma regra para texto em LIB:2274). O controle S4-37 da própria bateria espera isso para a cor.
- **Develop:** mantém a regra, chamada "decision (a) of the component contract" (DEV:`logic/swap.cljc`, `carried-text-overrides`). Unit falha, como esperado.
- **Ressalva:** o upstream trata 13909 como defeito (marco 2.21).

## G06 token posterior no principal vence ajuste cru — BUG, PERDE
- **Causa:** o ajuste cru marca `:content-group`/`:text-content-attribute`, mas `generate-update-tokens` consulta `:text-font-group`/`:fill-group`. A cópia recebe o nome do token e a propagação escreve o valor.
- **Develop:** corrigido pela leitura (DEV:LIB:2093 usa `txt/text-overrides` + `style-unit-of`). O unit que diz o contrário é inválido (correção 1).

## G07 dois tokens de mesmo valor — BUG, CALADO
- **Causa:** `WS/tokens/propagation.cljs:78,128` agrupa atributos por valor resolvido e escolhe uma só ação por grupo.
- **Develop:** corrigido (`logic/tokens_propagation.cljc` grava por atributo).

## G08 token de margem em outra página — BUG, CALADO
- **Causa:** `shape-ids-with-layout-parent` (`WS/tokens/application.cljs`) procura as formas só na página aberta.
- **Develop:** corrigido (usa os objetos da página alvo).

## G09 token não refaz layout em outra página — BUG, CALADO
- **Causa:** `update-layout` (`WS/shape_layout.cljs:417`) e `update-layout-child` (:666) emitem `:layout/update` sem `:page-id`; `update-layout-positions` (:105) descarta ids de fora da página aberta.
- **Develop:** corrigido (o layout entra na mesma mudança).
- **Contorno:** mudar tokens com a página dos principais aberta.

## G10 filhos de grid — BUG, CALADO
- **Causa:** `updatable-attrs` (LIB:55) exclui atributos de item de layout; quem os copia, `update-flex-child-copy-attrs`, só roda se o principal é flex (LIB:1079).
- **Develop:** corrigido (`update-layout-children`, flex ou grid; unit passa).

## G11 principal de flex para grid — BUG, MANUAL
- **Causa:** `merge-cells` (LAY:1736) parte das células da *cópia* e ignora as que só existem no principal. A cópia recém-virada grid não tem células, então `assign-cells` (LAY:1226) não acha célula livre, cria trilhas novas e distribui na ordem de `:shapes`, não na do principal. Bate com S6D-11: colunas 4,5,6 em vez de 3,2,1.
- **Não explicado:** células nulas em S6D-12 (cópia em outra página).
- **Develop:** parece corrigido (`copy-grid-cells`, DEV:LIB, parte das células do principal). Upstream 11417.

## G12 mín/máx com "ajustar ao conteúdo" — LIMITAÇÃO do motor, MANUAL
- **Causa:** `calc-auto-modifiers` (`common/geom/modifiers.cljc:202`) nunca aplica mín/máx. Falta de implementação, não decisão documentada: a documentação do usuário não traz a restrição. A expectativa do teste é legítima (é o que o CSS gerado faz).
- **Develop:** corrigido (`clamp`, DEV:`geom/modifiers.cljc:362`). Upstream 13053.
- **Contorno:** embrulhar num filho em "preencher".

## G13 mín/máx/margem da raiz não chegam às cópias — DIVIDIDO
- **Valor (S1-101, S7-D9): LIMITAÇÃO.** Docstring de `remove-swap-keep-attrs` (CTN:287): "properties that we don't have to propagate to copies". O controle S1-102 já trata margem assim.
- **S7-D10: BUG, CALADO.** O *nome* do token chega sem o valor. Mesma raiz de G14.

## G14 token de margem da cópia some — BUG, CALADO
- **Causa:** `generate-update-tokens` percorre todos os `sync-attrs`, inclusive os que não sincronizam na raiz. Por G03 a cópia não tem marca, então o token é removido e o valor fica.
- **Develop:** provavelmente presente (a restrição `content-only?`, DEV:LIB:2406, só vale para peça trocada).

## G15 cor/tipografia da biblioteca marca cópias — BUG, CALADO
- **Causa:** `generate-sync-shape :colors` (LIB:725) e `generate-sync-text-shape` (LIB:750) gravam sem `:ignore-touched`.
- **Develop:** corrigido (`logic/library_assets.cljc` grava com `:ignore-touched true`; unit passa). Upstream 13910.

## G16 redefinir tira o "preencher" — BUG, MANUAL
- **Causa:** `update-flex-child-copy-attrs` (LIB:2707) impõe à raiz da cópia o sizing do principal quando ele é `:auto`/`:fix`; no reset não há marca que proteja.
- **Ressalva:** a documentação diz que redefinir volta "ao estado do principal", mas esse atributo é tratado como posicionamento da cópia (G13).
- **Develop:** presente (unit falha). Upstream 5923.
- **Junta-se a G38 (S5-45/46):** mesma função.

## G17 grupos grossos (não texto) — LIMITAÇÃO, MENOR
- **Evidência:** comentário em CTK:48: "none of the attributes of the same group is changed". Raio, contorno, efeitos, padding, gap, margem, geometria e restrições são um grupo cada.
- **F-19:** repor a cor do principal não limpa a marca; não há redefinição por propriedade.
- **Develop:** igual, com sombra e espelhamento separados.

## G18 grupos grossos em texto — LIMITAÇÃO em 2.20.2, MANUAL
- **Evidência:** em `text-change-value` (LIB:1965) todo estilo divide a marca `:text-content-attribute`; mudança de estrutura mantém o conteúdo inteiro da cópia.
- **Ressalva:** o upstream aceita 13910/13912 como defeitos (2.21).
- **Develop:** grupos por estilo (`txt/style-units`, `merge-overrides`).

## G19 espelhar — BUG, CALADO
- **Causa:** `:flip-x`/`:flip-y` fora de `sync-attrs`.
- **Develop:** corrigido (`:flip-group`; unit passa).

## G20 interações — LIMITAÇÃO, MANUAL
- **Evidência:** `:interactions` existe só em `swap-keep-attrs` (CTK:148) e é retirada da raiz ao instanciar (`remove-swap-keep-attrs`, CTN:321). Comentário em LIB:135: "interactions are only kept on swap". F-15 está marcado como controle, mas a expectativa dele não vale no Penpot.
- **Develop:** igual (mesmo comentário, DEV:LIB:74); unit falha. A documentação do usuário não avisa.

## G21 sair da página logo após editar — BUG, PERDE
- **Causa:** `watch-component-changes` (`WS/libraries.cljs:1653`) junta commits com `debounce 0` e para em `::finalize-page`; o lote pendente é descartado. S1-111: cópia velha. S6D-10: `validate()` acusa 2 erros.
- **Develop:** provavelmente corrigido (comentário "Sync immediately, before the next edit changes the base"); não executado. Upstream 13246 (2.20.3).
- **Contorno:** esperar cerca de 2 s antes de trocar de página; tocar de novo no principal.

## G22 renomear token pela API — SÓ API, CALADO
- **Causa:** `token.name =` chama só `update-token` (`plugins/tokens.cljs`), sem remapear referências. A interface pergunta e remapeia (documentado em design-tokens).
- **Develop:** presente (mesmo setter).
- **Contorno:** renomear pela interface.

## G23 (S2-050) renomear com o nome em outro conjunto — BUG, CALADO
- **Causa:** `WS/tokens/remapping.cljs` remapeia todas as formas, mas só renomeia o token do conjunto selecionado. O conjunto escuro fica com o nome velho e deixa de valer. Nomes iguais entre conjuntos são uso documentado.
- **Develop:** provavelmente presente (`generate-rename-tokens` renomeia só `set-id`; "shapes always follow"); não vi se a interface avisa.
- **Contorno:** renomear em cada conjunto.

## G24 (S2-052) token.value pela API — SÓ API, CALADO
- **Causa:** o setter emite `update-token`, que não propaga (a interface emite `propagate-workspace-tokens` à parte).
- **"Corrige ao recarregar" está errado:** não há propagação na abertura do arquivo. A explicação provável é outro caso do mesmo lote ter disparado a propagação, que cobre todas as páginas.
- **Develop:** corrigido (`commit-token-changes`). Upstream 13517/13454.
- **Contorno:** desligar e ligar o conjunto.

## G25 (S2-054/055) apagar token — BUG, CALADO
- **Causa:** `delete-token` não propaga, e a interface também não chama a propagação (`main/ui/workspace/tokens/management.cljs:167-180`). Vale para API e interface. Mesma ressalva de G24 sobre recarregar.
- **Develop:** corrigido (`commit-token-changes`). Upstream 13083.
- **Contorno:** desligar e ligar um conjunto.

## G26 applyToken — SÓ API, DIVIDIDO
- **S0-03 (MENOR):** `applyToken` chama `toggle-token` (`plugins/shape.cljs:1843`); a segunda chamada remove. `index.d.ts` não documenta. Upstream 13736.
- **S2-076 (CALADO):** `toggle-token` só procura na página aberta; id de fora vira lista vazia, sem erro.
- **Develop:** os dois presentes.
- **Contorno:** checar `shape.tokens` antes; abrir a página antes.

## G27 troca de variante perde tamanho — LIMITAÇÃO em 2.20.2, MANUAL
- **Evidência:** `switch-fixed-layout-geom-change-value` (LIB:2360) usa o tamanho da variante nova quando o sizing é `:fix`; há testes oficiais ("When :fix is set, the width should NOT be preserved on switch"). O `resize` do plugin põe os dois eixos em Fix, por isso falha ao vivo e passa no unit, que não põe `:fix`.
- **Develop:** mudou. Se as duas variantes têm o mesmo tamanho, o da cópia é mantido (DEV:`variants_switch_test.cljc:4533`); se diferem, vale o da nova.

## G28 troca de variante perde espelhamento — BUG, MANUAL
- **Causa:** a de G19. **Develop:** corrigido (unit passa). Upstream 13911.

## G29 troca perde fill/margem/absoluto interno — BUG, PERDE
- **Causa:** a troca percorre `updatable-attrs`, que exclui os atributos de item de layout; só a raiz os guarda.
- **Develop:** corrigido (`update-attrs-on-switch` em DEV:`swap.cljc` inclui os filhos; unit passa).

## G30 variantes aninhadas — DIVIDIDO
- **S4-50: BUG, MANUAL.** `generate-keep-touched` (`logic/variants.cljc`) soma as marcas de toda a cadeia de referência e carrega trocas feitas no principal externo (`outer-swaps`, `repoint-outer-swapped`). É proposital em 2.20.2, mas o upstream aceita 13933 como defeito. **Develop:** corrigido para a troca ("the swap belongs to that main, so they go with the old copy"); para a cor, provável.
- **S4-51: BUG, PERDE.** Vai para G36: filhos novos no principal têm ids novos, e a cópia apaga e recria os seus. **Develop:** indeterminado. Upstream 8266.

## G31 (S4-64) nome de variante — ERRO DE TESTE
- O caso "corrige" o nome para `B`. O formato documentado é `propriedade=valor` (variants.njk; `variantError` em `index.d.ts`), então `B` é tão inválido quanto `A`. O controle com `Estado=B` passa. Não testa o upstream 13640.

## G32 principal em outra página — SÓ API (até onde li), DIVIDIDO
- **Causa comum:** `add-new-variant` e `transform-in-variant` (`WS/variants.cljs:352,491`) usam a página aberta.
- **S4-71 (MENOR):** não faz nada e não avisa.
- **S6D-16 (PERDE):** cria quadro solto na página errada e o arquivo fica inválido (`child-not-found`).
- **Develop:** `add-new-variant` igual; `transform-in-variant` reescrito, ainda na página aberta; efeito indeterminado.
- **Contorno:** abrir a página do principal antes.

## G33 (S4-75) library.components — SÓ API, MENOR
- Filtro proposital: `(remove is-secondary-variant?)` (`plugins/library.cljs:1156`). `index.d.ts` não avisa. Upstream 13213. **Develop:** igual.
- **Contorno:** `variants.variantComponents()`.

## G34 trocar peça (swap) — DIVIDIDO, nenhum confirmado como bug
- **S5-14/15 (interface): LIMITAÇÃO, MANUAL.** A interface chama `component-swap` com `keep-touched? false` (`component-multi-swap`, `WS/libraries.cljs:1193`). Em develop isso está documentado: "The overrides are kept only when both components are variants of the same set".
- **S5-11 (nome, API): LIMITAÇÃO.** Os dois principais têm nomes diferentes: regra de G05.
- **S5-12 (tamanho, API): LIMITAÇÃO.** É G27.
- **Atenção em develop:** `swapComponent` passa a perder *todos* os overrides fora de variantes (`swap-keeps-touched?`, DEV:`plugins/shape.cljs:341`). Casos S5-01..10, que hoje passam, devem falhar lá.

## G35 componente dentro dele mesmo — REFORMULADO, SÓ API, DIVIDIDO
- **O título está errado: o ciclo não é aceito.** Em todos os casos "ninguém contém a si mesmo" é verdadeiro e o número de camadas não muda.
- **S5D-02..08 e 11: PERDE.** `appendChild`/`insertChild` não checam ciclo e não avisam. `generate-relocate` (`logic/shapes.cljc:466`) retira `:component-root` antes de mover; o movimento é recusado em `:mov-objects` (`files/changes.cljc:843`, `components-nesting-loop?`), mas a retirada fica. Resultado: `nested-copy-not-allowed`.
- **S5D-12: MENOR.** `switchVariant` recusa calado; arquivo válido.
- **Interface protegida:** o painel de camadas passa antes por `find-valid-parent-and-frame-ids` (`layer_item.cljs:380`).
- **Develop:** `appendChild` continua sem checagem; provavelmente presente. Upstream 13639.
- **Contorno:** não inserir cópia de X dentro do principal de X; rodar `validate()` depois.

## G36 agrupar/embrulhar no principal — BUG, PERDE
- **Causa:** `compare-children` (LIB:1432) só casa filhos do mesmo pai. A camada que mudou de pai é "só da cópia" (apagada) e "só do principal" (recriada limpa): somem texto, cor e trocas.
- **Develop:** provavelmente presente. `compare-children` ainda compara só filhos diretos e o unit falha, mas o unit não passa pelo caminho real (correção 2). **Decide:** repetir G36 com `generate-main-propagation`. Upstream 13917/13698.
- **Contorno:** montar a estrutura do principal antes de personalizar cópias.

## G37 altura 60 x 61.5 — BUG do motor, MENOR; enquadramento invertido
- **A cópia (60) está certa; o principal (61.5) está errado.** Não é medição de texto.
- **Causa:** `layout-bounds` (`geom/shapes/flex_layout/layout_data.cljc:31`) aplica o padding sobre a altura *antiga*. Se topo+base passa dela, o retângulo inverte e o alinhamento central põe o rótulo (17 px) 1,5 px fora. Conteúdo vira 21,5; 21,5+40 = 61,5. A cópia de nível 3 é refeita depois e acerta.
- **Conferência:** falham 40>36, 40>32, 48>44, 60>44, 48>36; limpos 32<36 e 24<32. S3-054 e S3-069 também mostram 61,5, mas *passaram*, porque principal e cópia erraram juntos.
- **Limite:** conta feita à mão. **Decide:** botão centralizado com ícone maior que o rótulo, padding 6 para 20 de uma vez, ler a altura; um novo layout deve dar 60.
- **Develop:** provavelmente presente (essa parte não mudou).
- **Contorno:** subir o padding em passos ou mexer de novo no layout.

## G38 a esclarecer — DIVIDIDO
- **S2-015 (token em x): BUG, CALADO.** Mover a cópia reescreve o x absoluto dos filhos; `generate-unapply-tokens` entende como edição direta, solta o token, e `get-token-groups` marca `geometry-group`. Bate com o resultado (token nulo, marca no Ico). **Develop:** parece corrigido (guarda `same-place?`, "Position tokens are relative to the parent board"). **Contorno:** não usar token de posição em filhos de componentes.
- **S5-45/46 (120 x 224): BUG, CALADO.** Peça trocada em "preencher" perde o preencher quando o principal *dela* muda: o valor é mantido na troca sem a marca (`generate-new-shape-for-swap`, LIB:3025), e `update-flex-child-copy-attrs` impõe o `:fix`. Mesma função de G16. Afeta o padrão de slots. Os casos não leram o modo; confirmar com `horizontalSizing` após a mudança. **Develop:** indeterminado (há tratamento novo, `update-swapped-placement`). **Contorno:** reaplicar "preencher" na cópia depois da troca, para criar a marca.
- **S6-45: SÓ API, MENOR.** `instance()` de componente apagado devolve proxy com id vazio em vez de erro (`plugins/library.cljs:931`); o caso quebra ao buscar `''`. Não há sinal de dano ao arquivo.
- **S9-14: ERRO DE TESTE.** A ação é `q.set('escuro')`, que só *busca* o conjunto existente e não o liga ("a ação mudou alguma coisa" = false). O Ctrl+Z desfez a montagem. Usar `toggleActive()`.
- **S9-27: ERRO DE TESTE.** `novo` == `main` no ctx: o caso leu o principal original (correção 3). O código instancia uma cópia (`WS/pages.cljs:193`). Buscar com `q.pg(dup).getShapeById(id)`. Refazer S9-26 junto.

---

## Causas únicas após juntar
- Mapa atributo/token incompleto: G01, G02, G03, G14 e S7-D10.
- `update-flex-child-copy-attrs`: G16 + S5-45/46.
- Espelhamento fora de `sync-attrs`: G19 + G28.
- Filhos recriados em vez de movidos: G36 + S4-51.
- Tamanho Fix na troca: G27 + S5-12.
- Regra "variantes precisam concordar": G05 + S5-11.
- Token sem propagação: G24 + G25.
