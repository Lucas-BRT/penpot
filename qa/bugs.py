"""Fonte unica dos bugs confirmados: gera o corpo das issues (ingles) e as linhas do catalogo (portugues).
Campos: id, sev, via (UI = reproduzido pela interface no frontend oficial; API = so por plugin/MCP), casos, en, passos, exp, act, causa, v221, contorno, up, pt, pt_c."""
FAIL="Still present: the same unit test fails on tag `2.21.0-RC1` (38f74ecc04) and on `develop` (779bb1b15c)."
PASS="Fixed there: the same unit test fails on 2.20.2 and passes on tag `2.21.0-RC1` (38f74ecc04) and on `develop` (779bb1b15c)."
READ="Looks fixed on `develop` (779bb1b15c) from reading the code: %s. Not run."
PROB="Probably still present on `develop` (779bb1b15c) from reading the code: %s. Not run."
LIB="common/src/app/common/logic/libraries.cljc"
S={'PERDE':'perde trabalho','CALADO':'quebra a cascata em silêncio','MANUAL':'exige ajuste manual','MENOR':'incômodo'}
B=[]
def b(sev,via,casos,en,passos,exp,act,causa,v221,contorno,pt,pt_c,sit,up=None): B.append(dict(id=f'B{len(B)+1:02d}',sev=sev,via=via,casos=casos,en=en,passos=passos,exp=exp,act=act,causa=causa,v221=v221,contorno=contorno,pt=pt,pt_c=pt_c,sit=sit,up=up))

b('PERDE','UI','U10 U11 S5-45 S5-46 S3-060 S7-H19',"Copy loses \"Width 100%\" when its main changes after a swap, or when overrides are reset",
["Create two components, `SlotA` and `SlotB`, both flex boards with fixed size 120 x 40.","Create a component `Card`: column flex board, fixed width 240, padding 8. Put a copy of `SlotA` inside and set it to \"Width 100%\".","Create a copy of `Card`. In that copy, select the slot and swap it to `SlotB` from the component menu. It still fills the card (224 wide).","Select the main of `SlotB` and change its fill color."],
"The swapped copy gets the new color and keeps \"Width 100%\" (224).","The copy gets the color and goes back to a fixed width of 120. The same happens with \"Reset overrides\" on any copy that fills its parent: the color is reset and the sizing goes from fill to fixed.",
"`update-flex-child-copy-attrs` ("+LIB+":2707) imposes the sizing of the main root on the copy root when it is `:auto` or `:fix`, unless the copy has a touched mark. A swap keeps the sizing without setting that mark (`generate-new-shape-for-swap`, same file, line 3025), and a reset clears it.",
FAIL,"After the swap, set the copy to \"Fix width\" and then to \"Width 100%\". That records the mark, and later changes of the main keep the sizing. Clicking \"Width 100%\" alone records nothing, because it is already selected. After a reset, set it again.",
'Peça em "preencher" volta a "fixo" quando o principal dela muda (depois de uma troca) ou ao redefinir','Depois de trocar a peça de um slot, clicar em "Largura fixa" e em seguida em "Largura 100%". Só o segundo clique não basta. Após redefinir, repor a largura.','continua','5923')
b('PERDE','UI','U09 S6-29 S6-30 S6D-01..06 S4-51',"Grouping or wrapping layers inside a main discards the overrides of its copies",
["Create a component `Button` with a text layer `Label`.","Create a copy and change its text to \"Save\".","In the main, select `Label` and press Ctrl+G."],
"The copy gets the new group and its text is still \"Save\".","The copy gets the group, but the text is back to the one of the main. Text, colors and swapped instances inside the moved layers are lost. Wrapping in a board does the same, and so does switching a nested variant in the main when its copies have text overrides.",
"`compare-children` ("+LIB+":1432) only matches children of the same parent. A layer that changed parent is seen as \"only in the copy\" (deleted) plus \"only in the main\" (created clean).",
FAIL+" On those versions the test goes through `generate-main-propagation`.","Finish the layer structure of a main before customizing its copies.",
'Agrupar ou embrulhar camadas no principal apaga textos, cores e trocas das cópias','Fechar a estrutura de camadas do principal antes de personalizar cópias.','continua','13917, 13698, 8266')
b('PERDE','UI','U03 S3-033..039 S4-13 S4-14 S4-31 S4-33',"Spacing token applied to a copy is not recorded as an override and is lost on the next sync",
["Create a component `Button` (flex, padding 6/12) and a copy of it.","Create a spacing token with value 30.","Select the copy, right-click the token and choose Paddings > All. The copy gets padding 30.","Change the fill color of the main."],
"The copy gets the new color and keeps its padding token.","The copy gets the color, its padding goes back to 6/12 and the token is gone. Margin, gap, typography, text case and text decoration tokens behave the same way.",
"`get-token-groups` (common/src/app/common/types/container.cljc:611) maps those token attributes to keys that have no sync group, so nothing is marked as touched. The value is written with `:ignore-touched true`, and the next sync overwrites it.",
"Still present for padding: the same unit test fails on tag `2.21.0-RC1` and on `develop` (779bb1b15c). From reading the code, typography, text case and decoration look fixed there (not run).","Type a different raw value on the copy first, then apply the token.",
'Token de padding, gap, margem ou tipografia aplicado na cópia não vira override e some na próxima mudança do principal','Digitar antes um valor cru diferente na cópia e só depois aplicar o token.','continua (tipografia parece corrigida)')
b('PERDE','UI','U05 S4-03 S4-04 S4-05 S4-06 S4-10 S4-11 S2-079 S2-080',"Switching variant discards the text color of a copy when the mains use a color token",
["Create a variant set `Default` / `Hover`. In both mains, apply the same color token to the fill of the text.","Create a copy of `Default` and set the text color to a raw red.","Switch the copy to `Hover`."],
"The text stays red and has no token.","The text takes the token color of the main and has the token name of the main. Font size with a token behaves the same way.",
"`update-attrs-on-switch` ("+LIB+":2495) carries the text `:content`, but `:content` maps to no token attribute. The new text keeps the token name of the main, and the propagation that follows the switch writes the token value over the override.",
"Partly present: on tag `2.21.0-RC1` and on `develop` (779bb1b15c) the unit test shows the token name of the main still comes back on the recolored text. Whether the value is lost there was not verified.","Set the text color again after the switch.",
'Trocar de variante perde a cor (ou o tamanho) posta no texto da cópia quando os principais usam token','Repor a cor do texto depois da troca.','continua (nome do token); valor não verificado')
b('PERDE','UI','U06 U06b S3-043 S3-044',"A token added later to a main overrides the raw text style of its copies",
["Create a component with a text layer and a copy of it.","On the copy, type a font size of 30.","In the main, apply a font size token with value 22 to the text.","Edit the token value to 18."],
"The copy keeps 30 and has no token.","The copy gets the token name in step 3 and its size becomes 18 in step 4. Text color behaves the same way.",
"The raw change marks `:content-group` and `:text-content-attribute`, but `generate-update-tokens` ("+LIB+":1912) checks `:text-font-group` and `:fill-group`, so the token name is copied over the override.",
PASS,"Apply the tokens to the text of the main before overriding copies.",
'Token posto depois no principal passa por cima da cor ou do tamanho digitado no texto da cópia','Pôr os tokens nos textos do principal antes de ajustar cópias.','corrigido na RC1')
b('PERDE','UI','U08 S4-25 S4-26 S4-27',"Switching variant discards the sizing, margin and absolute position of inner layers",
["Create a variant set `Default` / `Hover`, each a flex board with an inner layer `Icon` of fixed size.","Create a copy of `Default` and set its `Icon` to \"Width 100%\".","Switch the copy to `Hover`."],
"`Icon` is still at \"Width 100%\".","`Icon` is back to a fixed width. Margins and absolute position set on inner layers of the copy are lost too.",
"The switch walks `updatable-attrs` ("+LIB+":55), which leaves out the layout item attributes. Only the root keeps them.",
PASS,"Set the layout item values again after the switch.",
'Trocar de variante perde "preencher", margem e posição absoluta das peças internas da cópia','Refazer esses ajustes depois da troca.','corrigido na RC1')
b('MENOR','UI','U01 U02 S0-02 S12-07 S2-030 S2-068 S2-071 S3-067',"Gap tokens: the token name never reaches the copies, and a new gap value does not detach the token",
["Create a component with a flex layout and a copy of it.","Select the main, right-click a spacing token and choose Gaps > All.","Select the copy and look at the gap."],
"The copy has the gap value and the gap token, as it does for padding.","The copy has the value but no token. The values still follow the token through the main, so this affects inspection and anything that reads the tokens of the copy. Separately, setting a raw gap on a layer with a gap token (tested through the Plugin API: `board.flex.columnGap = 33`) changes the value and leaves the token attached.",
"`shape-attr->token-attrs*` (common/src/app/common/types/token.cljc:441) has no case for `:layout-gap`. `generate-update-tokens` ("+LIB+":1912) and `generate-unapply-tokens` (common/src/app/common/logic/shapes.cljc:29) depend on it.",
FAIL,"None needed for the values: the copies follow the main. Detach the token before setting a raw gap from a script.",
'O nome do token de gap não chega às cópias (o valor chega), e pôr um gap cru por script não solta o token','Nada a fazer pelos valores: eles seguem o principal. Em script, soltar o token antes de pôr valor cru.','continua')
b('MENOR','UI','U22 S2-034 S2-035',"Text case and text decoration tokens: the token name never reaches the copies",
["Create a component with a text layer and a copy of it.","In the main, apply a text case token (`uppercase`) to the text.","Select the text of the copy."],
"The copy is uppercase and has the token.","The copy is uppercase but has no token. The value still follows later changes of the token through the main.",
"`sync-attrs` (common/src/app/common/types/component.cljc:48) has no `:text-transform` or `:text-decoration`, so `generate-update-tokens` never visits those tokens. The value arrives inside `:content`.",
FAIL+" The unit test covers text case; decoration has the same gap in the code.","None needed for the values: the copies follow the main.",
'O nome dos tokens de maiúsculas e de sublinhado não chega às cópias (o valor chega)','Nada a fazer: o valor segue o principal.','continua')
b('CALADO','UI','U15 S2-064 S2-066 S7-C7',"Editing a token does not update the layout of boards on other pages",
["On page B, create a hug-content flex board with one 20 x 20 child and a padding token of value 10. It is 40 wide.","Open page A.","Edit the token value to 40."],
"The board on page B is 100 wide and its child starts at 40.","The padding value on page B is 40, but the board is still 40 wide and the child still starts at 10.",
"`update-layout` (frontend/src/app/main/data/workspace/shape_layout.cljs:417) emits the layout update without the page id, and `update-layout-positions` (same file, line 105) drops the ids that are not on the open page.",
READ%"the layout goes into the same change","Edit the token with the affected page open. If it was already edited, open the affected page and turn the token set off and on; opening the page alone does not fix it.",
'Mudar um token não refaz o layout nas outras páginas: o valor muda, a posição e o tamanho não','Mudar o token com a página afetada aberta. Se já mudou, abrir a página e desligar e ligar o conjunto de tokens; só abrir não basta.','parece corrigido')
b('CALADO','UI','U14 S2-063 S7-H7',"Editing a margin token does not change layers on other pages",
["On page B, create a flex board with a child that has a margin token of value 10 on all sides.","Open page A.","Edit the token value to 40."],
"The child on page B has margin 40.","The child still has margin 10 while the token says 40.",
"`shape-ids-with-layout-parent` (frontend/src/app/main/data/workspace/tokens/application.cljs:247) finds no layout parent for layers that are not on the open page, so the update is skipped.",
READ%"it uses the objects of the target page","Edit margin tokens with the affected page open, or use padding and gap instead of margins.",
'Mudar um token de margem não muda peças de outras páginas','Evitar token de margem (usar padding e gap) ou editar com a página afetada aberta.','parece corrigido')
b('CALADO','UI','U13 S2-057 S2-060 S2-061',"Two tokens with the same value on one layer: only one of them updates",
["Create a border radius token and a stroke width token, both with value 4, and apply them to the same board.","Edit the radius token to 8.","Edit the stroke width token to 8."],
"Radius 8 and stroke width 8.","Radius 8 and stroke width 4. Height, padding and gap tokens that share a value behave the same way.",
"The propagation groups the attributes of a layer by resolved value and runs a single action per group (frontend/src/app/main/data/workspace/tokens/propagation.cljs:78 and 128).",
READ%"values are written per attribute","Avoid equal values at the moment of the change: move one token to a temporary value, then set the final one.",
'Dois tokens diferentes que ficam com o mesmo valor na mesma peça: só um deles atualiza','Passar um dos tokens por um valor temporário diferente e depois pôr o final.','parece corrigido')
b('CALADO','UI','S2-054 S2-055',"Deleting a token does not apply the value of the same token from another active set",
["Create two active sets that define the same color token with different values. The last one wins.","Apply the token to a layer.","In the tokens panel, delete the token from the winning set."],
"The layer takes the value of the remaining token.","The layer keeps the old value until some other token change triggers a propagation.",
"`delete-token` (frontend/src/app/main/data/workspace/tokens/library_edit.cljs:745) commits the change and does not call `propagate-workspace-tokens`. The panel does not call it either.",
READ%"token changes go through `commit-token-changes`","Turn any token set off and on again.",
'Apagar um token não aplica o valor do mesmo token em outro conjunto ativo','Desligar e ligar um conjunto qualquer.','parece corrigido','13083')
b('CALADO','UI','S2-050',"Renaming a token breaks the same token name in other sets",
["Create two sets, `light` and `dark`, that both define `background`. Apply `background` to a layer.","In `light`, rename the token from the panel and accept \"Remap tokens\".","Turn on `dark`."],
"The dark value applies, or the dialog warns that the name also exists in another set.","Layers point to the new name and `dark` still has the old one, so the dark value no longer applies.",
"The remap (frontend/src/app/main/data/workspace/tokens/remapping.cljs) moves the references of every layer but renames the token only in the selected set.",
PROB%"the rename touches only the given set and layers always follow","Rename the token in every set that defines it.",
'Renomear um token quebra o mesmo nome nos outros conjuntos (tema escuro deixa de valer)','Renomear em todos os conjuntos que têm o token.','provavelmente continua')
b('CALADO','UI','S3-047 S3-048 S3-049 S3-050 S8-04 S8-06',"Editing a library color or typography marks the copies as overridden",
["Create a library color and use it in the fill of a component. Create a copy.","Edit the library color. The copy follows.","Change the fill of the main to another color."],
"The copy follows the main.","After step 2 the copy is marked as overridden in its fill, so it ignores step 3. Library typographies, and colors used in text, do the same and also block text size changes.",
"`generate-sync-shape :colors` ("+LIB+":725) and `generate-sync-text-shape` (same file, line 750) write the new values without `:ignore-touched`.",
PASS+" The unit test covers the fill color.","Use color tokens instead of library colors inside components, or reset the overrides of the copies.",
'Editar uma cor ou tipografia da biblioteca marca as cópias como alteradas e bloqueia a herança','Usar tokens de cor em vez de cores da biblioteca dentro dos componentes.','corrigido na RC1','13910')
b('CALADO','UI','U21 S1-098 S1-099 S1-100 S7-F7..F10',"Sizing, margin and alignment of grid children do not sync to copies",
["Create a component whose main is a grid layout with a 20 x 20 child. Create a copy.","In the main, set the child to \"Width 100%\"."],
"The child of the copy also fills its cell.","The child of the main fills the cell. The one in the copy keeps a fixed sizing mode.",
"`updatable-attrs` ("+LIB+":55) leaves out the layout item attributes, and `update-flex-child-copy-attrs`, which copies them, only runs when the main is a flex layout (same file, line 1079).",
PASS,"Use a flex layout for component roots, or repeat the change in the copies.",
'Tamanho, margem e alinhamento dos filhos de uma grade não chegam às cópias','Usar flex nos componentes em vez de grade.','corrigido na RC1')
b('CALADO','UI','U18 S1-086 S1-106 S1-107 S4-24 S4-35',"Flipping a layer does not sync to copies and is lost on variant switch",
["Create a component with an inner layer and a copy of it.","In the main, select the layer and press Shift+H."],
"The layer is flipped in the copy as well.","Only the main is flipped. A flip made in a copy is also lost when the copy switches variant.",
"`:flip-x` and `:flip-y` are missing from `sync-attrs` (common/src/app/common/types/component.cljc:48).",
PASS,"Draw a mirrored version instead of flipping, or flip each copy.",
'Espelhar uma peça não chega às cópias e se perde na troca de variante','Ter um ícone próprio para cada lado em vez de espelhar.','corrigido na RC1','13911')
b('CALADO','UI','U25 S2-015',"X/Y position tokens on inner layers are dropped when a copy is moved",
["Create a non-layout board with an inner layer, and apply a dimension token of value 10 to the X of that layer.","Turn the board into a component, create a copy and move the copy.","Edit the token value to 30."],
"The inner layer is at 30 in the main and in the copy.","Only the main changes. The copy lost the token when it was moved, and its layer is marked as overridden.",
"Moving the copy rewrites the absolute position of its children. `generate-unapply-tokens` (common/src/app/common/logic/shapes.cljc:29) takes it for a direct edit and detaches the token.",
READ%"position tokens are treated as relative to the parent board","Use a layout with padding and gap instead of position tokens.",
'Token na posição X/Y de uma peça interna some da cópia quando ela é movida','Não usar token de posição: usar flex com padding e gap.','parece corrigido')
b('CALADO','API','S7-D10 S2-075 S7-H8 U16b',"Token names on a copy root are changed for attributes that do not sync there",
["Create a component and put a copy of it inside a flex board.","Through the Plugin API, apply a margin token to the copy: `copy.applyToken(token, ['marginLeft'])`.","Change the fill of the main."],
"The copy keeps its margin and its token.","The copy keeps the margin value and loses the token name. In the other direction, a `minWidth` token applied to the root of a main puts the token name on the copy without the value. From the token context menu, the margin token did survive in our test.",
"`generate-update-tokens` ("+LIB+":1912) walks every entry of `sync-attrs`, including those that are not synced on a copy root.",
"Still present: the unit test for the margin case fails on tag `2.21.0-RC1` (38f74ecc04) and on `develop` (779bb1b15c).","Apply margin tokens to copies from the token context menu. Do not put min/max tokens on the root of a main.",
'Nome do token na raiz da cópia some (margem) ou chega sem o valor (mín/máx)','Aplicar margem em cópias pelo menu do token; não pôr token de mín/máx na raiz do principal.','continua')
b('PERDE','UI','U07b S1-111 S6D-10',"Leaving the page right after editing a main cancels the sync of its copies",
["Have a main on page A and a copy on page B.","Select the main and type a new fill color in the Design tab. Do not press Enter.","Click page B in the pages list."],
"The copy is updated.","The main has the new color and the copy keeps the old one, with no warning. It failed in 11 of 19 attempts. Pressing Enter before clicking the page worked in every attempt. From a plugin, changing the main and calling `penpot.openPage()` right away does the same, and when the change is structural `penpot.currentFile.validate()` reports errors.",
"`watch-component-changes` (frontend/src/app/main/data/workspace/libraries.cljs:1653) buffers commits and stops at `::finalize-page`, which drops the pending batch.",
READ%"the sync runs immediately after the edit","Press Enter and wait for the change to apply before leaving the page. In scripts, wait about two seconds. If a copy was left behind, change the main again.",
'Sair da página logo após editar o principal cancela a sincronização: as cópias ficam velhas em silêncio','Apertar Enter e esperar um instante antes de trocar de página; em scripts, 2 s. Se uma cópia ficou para trás, mexer de novo no principal.','parece corrigido','13246')
b('MANUAL','UI','U23 S9-14',"One undo after enabling a token set reverts the colors but leaves the set enabled",
["Create two sets that define the same color token. Apply the token to a layer and leave the second set off.","Turn on the second set. The layer changes color.","Press Ctrl+Z once."],
"The set is off again and the layer has its first color.","The layer has its first color and the set is still on, so the panel and the canvas disagree.",
"`toggle-token-set` (frontend/src/app/main/data/workspace/tokens/library_edit.cljs:453) commits the change of the set and then the propagation as a separate undo entry.",
READ%"both go into one undo action through `commit-token-changes`","Turn the set off from the panel instead of using undo.",
'Um Ctrl+Z depois de ligar um conjunto de tokens desfaz as cores, mas o conjunto continua ligado','Desligar o conjunto no painel em vez de desfazer.','parece corrigido')
b('MANUAL','API','S4-50',"Switching a nested variant in a copy carries over changes that belong to the outer main",
["Create a variant set `A` / `B` that contains an `Icon` instance, and a component `Panel` that contains `A`.","In the main of `Panel`, swap the icon for another component and change its color.","Create a copy of `Panel` and switch the nested piece from `A` to `B`."],
"The copy shows `B` as defined, with its own icon.","The copy shows `B` with the swapped icon and the color set in the main of `Panel`.",
"`generate-keep-touched` (common/src/app/common/logic/variants.cljc) adds up the marks of the whole reference chain, so changes made in the outer main are treated as overrides of the copy.",
READ%"the swap belongs to the outer main and is not carried","Swap the icon again after the switch.",
'Trocar a variante de uma peça aninhada arrasta a troca e a cor feitas no principal de fora','Refazer a troca do ícone depois.','parece corrigido','13933')
b('MANUAL','API','S1-104 S6D-11 S6D-12 S7-F15',"Changing a main from flex to grid reorders the children in the copies",
["Create a component with a flex row of three children and a copy of it.","Through the Plugin API, change the main to a grid layout (`board.addGridLayout()`)."],
"The copy has the same children in the same cells as the main.","The main uses columns 1 to 3 and the copy uses columns 4 to 6, in reverse order.",
"`merge-cells` (common/src/app/common/types/shape/layout.cljc:1736) starts from the cells of the copy, which has none yet, and `assign-cells` (same file, line 1226) then creates new tracks.",
READ%"the cells of the main are copied","Create the component with its final layout type.",
'Passar o principal de flex para grade embaralha os filhos nas cópias','Definir flex ou grade antes de criar cópias.','parece corrigido','11417')
b('MENOR','UI','U20 S2-005 S2-029 S2-038 S2-051 S2-070 S2-086',"Hug-content board gets a wrong height when the padding exceeds its previous height",
["Create a row flex board, hug content, align center, padding 6, with two children: 20 x 20 and 30 x 17. It is 32 high.","Type 20 in the vertical padding."],
"The board is 60 high (20 + 20 + 20).","The board is 61.5 high.",
"`layout-bounds` (common/src/app/common/geom/shapes/flex_layout/layout_data.cljc:31) applies the padding over the previous height. When top + bottom exceeds it, the rectangle inverts and the smaller child is centered 1.5 px off. This explanation comes from a hand calculation that matches the measured values.",
PROB%"this function did not change","Raise the padding in steps, or touch the layout again.",
'Altura errada (61,5 em vez de 60) quando o padding novo é maior que a altura antiga','Subir o padding em passos ou mexer de novo no layout.','provavelmente continua')
b('PERDE','API','S5D-02..08 S5D-11',"Plugin API: inserting a copy into its own main is silently refused and leaves the file invalid",
["Create a component `A` and an instance of it.","Call `A.mainInstance().appendChild(instance)`.","Call `penpot.currentFile.validate()`."],
"The call throws and nothing changes.","The call returns normally and nothing is moved, but `validate()` reports one error (`nested-copy-not-allowed`).",
"`generate-relocate` (common/src/app/common/logic/shapes.cljc:466) removes `:component-root` from the instance before the move. The move is then refused in `:mov-objects` (common/src/app/common/files/changes.cljc:843), but the removal stays. From reading the code, the layers panel checks for this first.",
PROB%"`appendChild` still has no check","Do not insert a copy of a component into its own main. Run `validate()` after structural scripts.",
'API: pôr uma cópia dentro do próprio principal é recusado em silêncio e deixa o arquivo inválido','Não fazer isso em scripts; rodar `validate()` depois de mudar estrutura.','provavelmente continua','13639')
b('PERDE','API','S6D-16 S4-71',"Plugin API: variant calls on a main from another page do nothing or leave the file invalid",
["Create a component on page A and open page B.","Call `component.transformInVariant()`.","For a variant set on page A, call `variants.addVariant()`."],
"The call works on page A, or throws.","`transformInVariant()` creates a loose board on page B and `validate()` reports an error. `addVariant()` does nothing and gives no error.",
"`transform-in-variant` and `add-new-variant` (frontend/src/app/main/data/workspace/variants.cljs:491 and 352) use the open page.",
"`add-new-variant` is unchanged on `develop` (779bb1b15c). `transform-in-variant` was rewritten there and still uses the open page; its effect was not verified.","Open the page of the main before calling these methods.",
'API: criar variantes com o principal em outra página não faz nada ou deixa o arquivo inválido','Abrir a página do principal antes.','provavelmente continua')
b('CALADO','API','S2-047 S2-048',"Plugin API: renaming a token does not update the layers that use it",
["Apply a token to a layer.","Set `token.name = 'new.name'`."],
"Layers and aliases follow the new name, as the panel does with \"Remap tokens\", or the documentation says they do not.","The token is renamed and every layer and alias still points to the old name.",
"The setter in frontend/src/app/plugins/tokens.cljs only emits the token update. The panel runs the remap separately.",
PROB%"the setter is the same","Rename from the tokens panel.",
'API: renomear um token não atualiza quem o usa','Renomear pelo painel de tokens.','provavelmente continua')
b('CALADO','API','S2-052',"Plugin API: changing a token value does not update the layers that use it",
["Apply a token to a layer.","Set `token.value` to another value and wait."],
"The layer takes the new value, as it does when the token is edited in the panel.","The layer keeps the old value until some other token change triggers a propagation.",
"The setter in frontend/src/app/plugins/tokens.cljs emits the token update without `propagate-workspace-tokens`.",
READ%"token changes go through `commit-token-changes`","Toggle the token set off and on after changing the value.",
'API: mudar o valor de um token não atualiza as peças','Desligar e ligar o conjunto depois de mudar o valor.','parece corrigido','13517, 13454')
b('CALADO','API','S2-076',"Plugin API: applyToken on a layer of another page does nothing and gives no error",
["Keep a reference to a layer on page A and open page B.","Call `layer.applyToken(token, ['paddingLeft'])`."],
"The token is applied, or the call throws.","Nothing changes and no error is raised.",
"`toggle-token` looks up the layers on the open page only, so the list ends up empty.",
PROB%"the lookup is the same","Open the page of the layer first and check `layer.tokens` afterwards.",
'API: aplicar token em peça de outra página não faz nada e não avisa','Abrir a página antes e conferir `shape.tokens` depois.','provavelmente continua')
b('MENOR','API','U30 S0-03',"Plugin API: calling applyToken twice removes the token",
["Call `layer.applyToken(token, ['borderRadiusTopLeft'])` twice."],
"The token is still applied, or the documentation describes a toggle.","The second call removes the token.",
"`applyToken` (frontend/src/app/plugins/shape.cljs:1843) calls `toggle-token`.",
PROB%"it still toggles","Check `layer.tokens` before calling it.",
'API: chamar applyToken duas vezes remove o token','Conferir `shape.tokens` antes de chamar.','provavelmente continua','13736')
b('MENOR','API','S6-45',"Plugin API: instance() of a deleted component returns a broken shape instead of an error",
["Keep a reference to a library component and delete the component.","Call `component.instance()` and read the `id` of the result."],
"The call throws, or returns a valid copy.","The call returns a shape with an empty id. Using it fails later with `invalid string '' for uuid`.",
"The `instance` method in frontend/src/app/plugins/library.cljs:931 does not check that the component still exists.",
"Not verified on 2.21.","Check that the component is still in `library.components` first.",
'API: instanciar um componente apagado devolve uma peça quebrada em vez de erro','Conferir antes se o componente ainda está em `library.components`.','não verificado')

b('CALADO','UI','S8-16',"A file that uses the tokens of a library keeps old values if the token changed while the file was closed",
["Create a library with a color token. In another file, set that library as the tokens source and apply the token to a local layer.","Close that file. In the library, change the token value.","Open the file again."],
"The layer shows the new value, or the library update notice appears.","The tokens panel has the new value, the layer keeps the old color and no notice appears.",
"Token values are only written to layers by `propagate-workspace-tokens`. When a file is opened, the only call we found is inside the library update notice (frontend/src/app/main/data/workspace/libraries.cljs:1599), which does not appear in this case.",
READ%"the workspace propagates the tokens of the source library when it opens","Turn a token set off and on again after opening the file.",
'Arquivo que usa tokens de uma biblioteca fica com o valor antigo se o token mudou enquanto ele estava fechado, sem aviso','Ao abrir o arquivo, desligar e ligar um conjunto de tokens.','parece corrigido','13886')
b('MENOR','API','S8-09',"Plugin API: isVariantHead() returns false for copies of library variants",
["Publish a library with a variant set.","In another file, create a copy of one of its variants with `component.instance()`.","Call `copy.isVariantHead()`."],
"`true`.","`false`. Switching the variant of that copy works, so only the check is wrong.",
"The method looks up the component in the open file instead of the library of the copy (frontend/src/app/plugins/shape.cljs:1879).",
READ%"it uses the `:component-file` of the shape","Call `copy.component().isVariant()` instead.",
'API: `isVariantHead()` devolve falso em cópias de variantes de biblioteca','Usar `copia.component().isVariant()`.','parece corrigido')

O={'PERDE':0,'CALADO':1,'MANUAL':2,'MENOR':3}
B.sort(key=lambda x:(x['via']!='UI',O[x['sev']])); M={x['id']:f'B{i+1:02d}' for i,x in enumerate(B)}  # numero provisorio -> final, por gravidade
def corpo(x):
    api=x['via']=='API'
    ev=("Reproduced on a self-hosted 2.20.2 through the Plugin API, in more than one clean run. The frontend was the official 2.20.2 plus the fix for issue 1 of this fork (padding tokens per side), which does not touch this code."
        if api else "Reproduced on a self-hosted 2.20.2 with Playwright: the setup used the Plugin API and the decisive action was made in the workspace interface.")
    if not api: ev+=(" The frontend was the official `penpotapp/frontend:2.20.2` image." if x['casos'].startswith('U') else " The frontend was the official 2.20.2 plus the fix for issue 1 of this fork (padding tokens per side), which does not touch this code.")
    t=f"> Written with AI assistance. {ev}\n\n### Steps to reproduce\n\n"+'\n'.join(f"{i+1}. {p}" for i,p in enumerate(x['passos']))
    t+=f"\n\n### Expected\n\n{x['exp']}\n\n### Actual\n\n{x['act']}\n\n### Cause\n\n{x['causa']}\n\nLines refer to tag 2.20.2.\n\n### Status on 2.21\n\n{x['v221']}\n\n### Workaround\n\n{x['contorno']}\n"
    if x['up']: t+=f"\nRelated upstream issue numbers (plain text on purpose): {x['up']}.\n"
    return t
if __name__=='__main__':
    import sys
    for x in B: print(M[x['id']],'era',x['id'],x['sev'],x['via'],x['sit'],'|',x['en'],len(x['en']))
