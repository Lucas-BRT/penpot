---
name: penpot-api-armadilhas
description: Comportamentos do Penpot 2.18 (API de plugin/MCP) descobertos por teste, que quebram edições em silêncio
metadata:
  type: reference
---

- Só edita a página aberta: `await penpot.openPage(page,false)` antes.
- Cópia de componente tem estrutura fechada (`appendChild` falha). Slots = componente `Slot` aninhado + `swapComponent()`; funcionou com 3 níveis.
- Trocar um slot por componente do mesmo tipo do hospedeiro (Row em Row) joga a peça para a primeira posição.
- Aplicar só o token numa cópia não marca override e se perde na sincronização: gravar o valor e depois o token.
- Sincronização principal → cópias em outras páginas leva até ~6 s e é cancelada se a página muda antes: esperar ~7 s.
- Texto só é remedido quando renderizado na viewport; depois de mudar um principal, dar zoom na tela e remedir, senão some ou desloca na exportação.
- `fill` dentro de `fit` no mesmo eixo vira `fix`. Não há porcentagem em flex.
- Borda centralizada + clip no pai corta a borda: usar stroke interno, sem clip.
- `applyToken` num lado só do padding/margem não muda o tipo para `multiple`: esquerda e baixo são ignorados. Contorno: `flex.paddingType='multiple'`. Corrigido no nosso frontend local (ver [[penpot-local-agente]]); a 2.20.2 oficial ainda tem o bug. Issue: https://github.com/Lucas-BRT/penpot/issues/1.
- `applyToken` é liga/desliga: aplicar de novo um token já aplicado remove o vínculo e deixa só o valor (penpot/penpot#13736). Checar `shape.tokens` antes.
- Auditar também valores SEM token e a posição real dos filhos, não só token x valor.
- Editar valor direto numa cópia marca override (`touched`) e ela deixa de herdar do principal: mudar SEMPRE no principal. Conferir `touched` no get-file.
- Tirar override: `resetOverrides()` apaga também texto e, em peça de slot trocado, desfaz a troca (a peça some). Nesses casos trocar por Slot e de volta pelo componente, e repor o texto.
- Mudar o gap no principal sincroniza o valor nas cópias, mas não o nome da variável: reaplicar só o token nas cópias (não marca override).
- Select: padding lateral 8/8 (`spacing.3`), gap 4 (`spacing.1`), decisão do usuário em 2026-12-29.
- Limpar só a marca de override (preferir a isto em vez de reset/swap): RPC `update-file` com operação `set-touched`; script `agente/ferramentas/touch.py` (só age quando o gap já é igual ao do principal). Funcionou em 89 cópias sem mudar mais nada.
- A auditoria `aud.py` ignora valor 0: conferir também principais com gap 0 e 2+ filhos.
- Causa dos textos com medida velha (só até a 2.18; corrigido e testado na 2.20.2, inclusive em componente aninhado em outra página): `sync-file` (2.18.7) atualiza o layout das cópias mas não chama a remedição de texto; só swap chama, e só na página aberta. Não é por ser headless (`visibilityState` = visible). Ordem no fim: Islands (principais) → quadro do projeto → Page 1.
- Posição velha dentro de peça fit: reaplicar `texto.layoutChild.horizontalSizing='auto'` força o pai a recalcular sem criar override. `aud.py` acusa "MEDIDA VELHA" e "PASSA DO PAI".
- Nomes em scripts colidem com os do lib.js (V, row...): embrulhar em `return await (async()=>{...})()`.
- 2.20: espessura de borda usa um token por lado (`strokeWidthTop`...), `strokeWidth` é só atalho.
- Mudar `token.value` pelo plugin não propaga às peças (testado na 2.20.2): desligar e ligar o conjunto (`set.toggleActive()`) propaga.

Contexto: [[penpot-local-agente]].
