# Lacunas do Penpot 2.20.2 frente ao Figma

Só entra aqui o que um script não consegue decidir sozinho. O que dá para demonstrar ao vivo está em `casos/f.js` (coluna "Caso").

- **Status:** *não existe*, *parcial* ou *existe*. Vale para a etiqueta 2.20.2; "previsto" vem do roteiro citado em `pistas-issues-e-figma.md` e é meta, não promessa.
- **Como foi verificado:** arquivo:linha é relativo a `~/Projects/penpot-qa` e foi lido, não executado. "Pistas" = tabela B de `pistas-issues-e-figma.md`, não reconferida aqui.

| Recurso do Figma | Como foi verificado | Status | Contorno | Impacto | Caso |
|---|---|---|---|---|---|
| Propriedade booleana (mostrar/esconder camada pelo painel) | `common/src/app/common/types/variant.cljc:501` só reconhece os pares on/off, yes/no e true/false de uma propriedade de variante; [#11963](https://github.com/penpot/penpot/issues/11963) | Não existe; previsto | Esconder a camada na cópia, ou variante true/false | Alto | F-02, F-03 |
| Propriedade de texto no painel | Pistas; as propriedades de componente são só as de variante | Não existe; previsto | Editar o texto direto na cópia | Médio | F-04 |
| Troca de instância com valores preferidos | Menu único de troca em `frontend/src/app/main/ui/workspace/sidebar/options/menus/component.cljs:662`; `docs/user-guide/design-systems/components.njk:165` diz que só o nível na biblioteca define o que aparece primeiro | Parcial | Agrupar as peças trocáveis no mesmo caminho de nome (`Icon / ...`) | Alto | F-06 (só a troca) |
| Expor propriedades de instâncias internas | Pistas; [#11738](https://github.com/penpot/penpot/issues/11738) | Não existe; previsto | Selecionar a peça interna (Ctrl+clique) | Alto | F-07, F-08, F-09 |
| Instâncias simplificadas | Pistas; o próprio Figma está retirando | Não existe | Desnecessário | Baixo | – |
| Tema (modo) por quadro | O estado dos temas é um só por arquivo: `:tokens-status` em `common/src/app/common/types/file.cljc:93`; nenhum atributo de forma guarda tema; [#11278](https://github.com/penpot/penpot/issues/11278) | Parcial (arquivo inteiro) | Variante `Tema` com tokens próprios, ou um arquivo por tema com a mesma biblioteca de tokens | Alto | F-10 |
| Escopo de variável escolhido por quem cria | Os atributos aceitos saem do tipo do token em `common/src/app/common/types/token.cljc`; não há campo de escopo | Parcial (só por tipo) | Convenção de nome (`texto.*`, `fundo.*`) | Baixo | – |
| Visibilidade ligada a variável | A lista de atributos de token em `common/src/app/common/types/token.cljc:386` não tem visibilidade | Não existe | Variante, ou token de opacidade (o espaço continua ocupado) | Médio | F-12, F-13 |
| Editar de uma vez as camadas iguais de várias variantes | A edição em massa cobre só os valores das propriedades: `component.cljs:395` e `docs/user-guide/design-systems/variants.njk:102` | Parcial | Montar as variantes sobre uma mesma peça de base | Alto | F-14 |
| Componentes interativos ("trocar para") | As ações possíveis estão em `common/src/app/common/types/shape/interactions.cljc:39` e não incluem troca de variante; [#11723](https://github.com/penpot/penpot/issues/11723) | Não existe; previsto | Sobreposições ou quadros duplicados no protótipo | Médio | F-15, F-16, F-17 |
| Redefinir uma única propriedade da cópia | Só há redefinição da cópia inteira: `frontend/src/app/plugins/shape.cljs:1637`, `common/src/app/common/logic/libraries.cljc:3149` e `components.njk:136` | Não existe | Repor à mão o valor do principal (F-19 mostra se volta a seguir), ou redefinir tudo e refazer o resto | Alto | F-19, F-20, F-21 |
| Cortar texto com reticências / máximo de linhas | Os atributos de texto em `common/src/app/common/types/text.cljc:32-112` não têm corte nem limite de linhas; [#4426](https://github.com/penpot/penpot/issues/4426) | Não existe | Caixa de largura fixa com corte (sem "…"), ou "…" digitado | Médio | F-24 |
| Seções no quadro de trabalho | A lista de tipos de forma em `common/src/app/common/types/shape.cljc:71` não tem nada equivalente | Não existe | Páginas e quadros grandes | Baixo | – |
| Ramificação (branching) | Nenhum comando de ramificação em `backend/src/app/rpc/commands/`; [#12208](https://github.com/penpot/penpot/issues/12208) | Não existe; previsto para 2.22.0 | Versão salva ou arquivo duplicado, sem mesclagem | Alto para bibliotecas | S9-24, S9-31 |
| Publicar só parte da biblioteca / esconder peças internas | `set-file-shared` recebe só o arquivo inteiro: `backend/src/app/rpc/commands/files.clj:1145`; [#13335](https://github.com/penpot/penpot/issues/13335) | Não existe | Prefixo `_` nos nomes internos (só convenção) | Médio | – |
| Biblioteca usada por outra equipe | `check-library-team-ownership!` exige a mesma equipe: `files.clj:1217`; [#10822](https://github.com/penpot/penpot/issues/10822) | Não existe | Exportar e importar uma cópia do arquivo | Médio | S9-32 (só exportar/importar) |
| Aceitar atualizações de biblioteca por componente | O aviso atualiza ou dispensa tudo (`frontend/src/app/main/data/workspace/libraries.cljs:1589-1614`); o painel de bibliotecas age por biblioteca inteira, não por componente; [#9830](https://github.com/penpot/penpot/issues/9830) | Parcial | Congelar um arquivo de biblioteca por versão | Alto | S8-03 |
| Análise de uso da biblioteca | `get-library-usage` (`files.clj:382`) dá só o número de arquivos que usam; nada por componente na documentação | Parcial | Script que conta cópias por componente | Baixo | F-28 |
| Code Connect | Nenhuma menção a token em `frontend/src/app/util/code_gen/`; [#11360](https://github.com/penpot/penpot/issues/11360) | Não existe | Anotação do componente com o nome no código | Médio | F-25, F-26 |
| Estilos de efeito e de grade | A biblioteca expõe só cores, tipografias, componentes e tokens (`plugins/libs/plugin-types/index.d.ts`, `Library`) | Parcial | Token de sombra | Baixo | F-27 |

Já existem e são exercitados em `casos/s7.js`: quebra de linha (S7-E), grade (S7-F), posição absoluta (S7-H) e mínimo/máximo, este só com "preencher" segundo o código e a [#13053](https://github.com/penpot/penpot/issues/13053) (S7-D).
