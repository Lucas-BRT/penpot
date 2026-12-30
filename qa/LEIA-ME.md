# Como escrever casos

Cada arquivo `casos/sN.js` é UMA expressão JavaScript: um array de casos (pode ser gerado com funções, ex. `[...props.flatMap(p=>niveis.map(n=>caso(p,n))), {...}]`, ou `(()=>{...; return [...]})()`). Exemplos que funcionam: `casos/s0.js`.

    {id:'S1-014', title:'curto, em português', hint:'auditoria 3 / upstream 13909 / -', kind:'probe'|'control',
     steps:[ async(q,ctx)=>{...; return {page, main, copy}} , "código Python de interface (g = página Playwright)", ... ],
     check: async(q,ctx)=>{ q.eq('o que', obtido, esperado) } }

- `q` está em `q.js`: LEIA inteiro. API completa: `~/Projects/penpot-qa/plugins/libs/plugin-types/index.d.ts`.
- Os passos passam dados só por `ctx`, que vira JSON: guarde IDs (`shape.id`), nunca objetos. `q.s(id)` devolve a peça. Sempre devolva `page`.
- Os valores entre passos não persistem de outro modo: cada passo é uma execução nova. Cada caso começa com `q.newPage()` e usa tokens via `q.tok/q.T` (nomes já levam o ID do caso, então casos não colidem).
- `check` roda duas vezes (ao vivo e após recarregar o arquivo): só leitura, sem mudar nada. `q.touched(id)` e `q.raw(id)` só funcionam aí, e só para IDs que estejam em `ctx` (e descendentes).
- O ESPERADO é o comportamento correto para quem desenha de forma modular (o que o Figma faz ou o que a documentação do Penpot promete), não o que o código faz hoje. FALHA = possível bug.
- UMA mudança por caso. Depois de mexer num principal: `await q.sync()`; se a cópia está em outra página: `await q.syncOff()` ANTES de trocar de página.
- A API só edita a página aberta (`await q.open(pageId)`).
- `token.value=` não propaga sozinho (defeito conhecido): use `q.setTok`, salvo se o caso testar justamente isso.
- Cada execução de passo tem limite de ~50 s. Mire em menos de 10 s por caso.
- Ponha asserções que separem as causas: valor, nome do token (`q.tk`), marca de override (`q.touched`), medida (`q.size`). Use `q.note` para informação que não decide.
- Para cada família de sondas inclua um `control` parecido que deve passar.
- Nada do projeto real do usuário; só nomes genéricos (Button, Card, Icon).
- Verifique a sintaxe com o que houver (`node --check` não serve para expressão; use `python3 -I sintaxe.py casos/sN.js` ).
