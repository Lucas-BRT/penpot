# Catálogo de QA: design modular no Penpot

## Situação na versão local 2.21 (30/12/2026)

Branch `local/2.21-rc1` no fork, commit `f3c8e9aee8`: 2.21 RC1 oficial + 41 commits. **Em uso na porta 9001 desde 30/12/2026.** Imagens `penpot-local/{frontend,exporter,mcp}:2.21.0-rc1-local1` e `penpot-local/backend:2.21.0-rc1-local2`.

Para voltar à 2.20.2: `docker-compose.antes-2.21.yaml` e o backup `backup-2.20.2-antes-2.21-20261230-1631/` (banco e arquivos). Perde o que foi desenhado depois da troca.

- **Bugs:** 32 dos 33 resolvidos, mais o do padding por lado. **Continua o B17** (S8-16): um arquivo que usa tokens de uma biblioteca não acompanha o valor mudado enquanto estava fechado. Contorno: desligar e ligar um conjunto de tokens. Aceitar o aviso de atualização funciona para componentes (S8-07).
- **Funções:** as 12 escolhidas estão prontas: F01, F02, F03, F04, F05, F06, F07, F10, F11, F12, F14 e comentário preso à camada.
- **Bugs a mais, achados nos testes e corrigidos:** exportar PNG, JPEG e SVG não funcionava (da RC1 oficial, ainda no `develop`); `relativeTo` de sobreposição pela API; layout perdido ao abrir outra página logo após editar; dados antigos entregues como já convertidos quando dois pedidos abriam o arquivo juntos pela primeira vez depois da atualização (da RC1 oficial; na 9001, 32 de 80 arquivos antes e 0 de 80 depois).

| Verificação | Resultado |
|---|---|
| Navegador (`e2e/novo.sh`), na 9001 | 54 de 54 |
| API (`rodarp.py`) | 643 de 690; as 47 estão explicadas abaixo |
| `common` / frontend / servidor | 3.301 / 4.111 / 3.638 testes, 0 falhas. `bisects-the-commits-to-find-the-invalid-one` falhou 1 vez com a máquina carregada e passou 3 de 3 depois |
| Gerativa (402) | 5 falhas, as mesmas da RC1 pura com a mesma semente |
| Projeto do usuário na 9001, antes e depois da troca | 3.009 camadas iguais, 7 quadros exportados iguais, `validate()` vazio |

### Limites das funções novas

- **F01:** só aparece com uma camada diretamente no principal, fora de cópia aninhada.
- **F02 (slot):** um componente não entra no próprio slot; não dá para criar um principal dentro do slot; o espaçamento do conteúdo segue o do slot; trocar por peça sem slot apaga o conteúdo; "atualizar principal" deixa o conteúdo só na cópia.
- **F03, F01, F05 e F12:** sem API de plugin para redefinir um item só.
- **F06:** um tema por quadro; visualizador e exportação mostram os valores salvos.
- **F10:** cópia antiga com interação própria fica marcada como alterada; dá para redefinir. Interação apagada só na cópia, antes desta versão, volta na primeira sincronização.
- **F11:** não funciona em link compartilhado quando o componente é de outra biblioteca; a API de plugin não conhece a ação.
- **F14:** a posição da reticência pode variar um caractere entre os dois desenhistas de texto; o CSS do Inspect não reproduz o corte em várias linhas.
- **Dados novos** (slot, tema por quadro, propriedades) podem ser perdidos ou recusados num Penpot oficial.

### Mudou em relação à 2.20.2 (vem da RC1 oficial)

- `swapComponent` pela API só mantém ajustes entre variantes do mesmo conjunto. Em outras trocas, texto, cor e "oculto" voltam ao padrão, como já era na interface (S5-01 a S5-12, S5-38). Scripts de troca de ícone precisam reaplicar o token.
- Mexer na estrutura de uma cópia pela API agora dá erro claro (S3-073, S3-075).
- Desligar no principal uma peça que a cópia trocou desfaz a troca na cópia (S6D-09).
- `applyToken` não retira mais o token quando chamado de novo (correção nossa, B30). Para retirar, ponha um valor cru.

### Os 47 casos de API que não passam

| Casos | Motivo |
|---|---|
| S3-002 a S3-015, S3-030, S4-08, S5-14, S5-15, S1-101, S7-D9, S7-D10, S4-75 | Regras do Penpot, já listadas em "Limitações de projeto" |
| S5-01 a S5-12, S5-38, S3-073, S3-075, S6D-09 | Mudanças da RC1, acima |
| S3-074, S6-50, S6-34 | Falham igual na RC1 pura. S6-34 (agrupar por script e Ctrl+Z) só falha depois de outros casos no mesmo arquivo; sozinho passa. Causa não investigada |
| F-05, F-07, F-17, F-19 | O caso mede a falta da função pelo caminho antigo; a função nova é testada em V01, V04, V08 e V12 |
| F-12, F-26 | Funções fora do escopo (F13, F15) |
| S10-500a, S10-500b | 500 cópias travam a tela por 1,7 s e 1,4 s; o limite do teste é 1 s. Medido com outras filas rodando |
| S8-15, S8-16 | S8-16 é o B17. S8-15: biblioteca em cadeia só atualiza se a do meio for aberta |

Tudo abaixo descreve a **2.20.2** e fica como histórico.

---

# Histórico: 2.20.2

Testei 690 casos no Penpot local, mais 44 pela interface com Playwright. São **32 bugs confirmados** e **21 funções do Figma que faltam ou são parciais**.

**O fluxo modular funciona, com cuidados.** No teste de manutenção (Button → Toolbar → Card → Tela), 14 de 15 tarefas saíram sem nenhum ajuste manual. A que falhou, trocar a variável de gap (B19), passa agora com a correção local.

## Regras práticas para trabalhar hoje

- **Aperte Enter depois de editar um principal e só então troque de página.** Clicar direto em outra página deixa cópias velhas, sem aviso (B07).
- **Feche a estrutura do principal antes de personalizar cópias.** Agrupar ou embrulhar camadas depois apaga textos, cores e trocas (B02).
- **Troca de variante:** confira cor de texto, "preencher" e margens internas depois de trocar (B04, B06).
- **Já não precisa de cuidado no Penpot local:** slot em "Largura 100%" (B01), token aplicado numa cópia (B03) e nome do token de gap (B19).
- **Token de tipografia ou decoração numa cópia:** ao trocar de variante, o valor fica, mas o nome do token some. Aplique o token de novo (S4-13, S4-14).
- **Depois de mudar uma variável de espaço ou tamanho, abra cada página que a usa e desligue e ligue o conjunto de tokens.** Só a página aberta refaz o layout (B08, B09).
- **Não deixe dois tokens com o mesmo valor na mesma peça** na hora de mudar um deles (B10).
- **Use tokens de cor, não cores da biblioteca,** dentro de componentes (B13).
- **Prefira flex a grade** nos componentes (B14, B29), e padding e gap a margem e posição X/Y (B09, B16).
- **Scripts pela API/MCP:** abra a página da peça antes de agir, espere 2 s antes de trocar de página (B07), confira `shape.tokens` antes de `applyToken` e rode `validate()` no fim (B22 a B31).

## Recomendação

**Esperar a 2.21 para o que ela já resolve e corrigir no fork o que continua.** A tag oficial `2.21.0-RC1` saiu em 28/12, ainda sem imagem Docker. Dos 32 bugs:

- **5 estão corrigidos nela, com teste:** B05, B06, B13, B14, B15.
- **12 parecem corrigidos no `develop`,** só por leitura do código: B07, B08, B09, B10, B11, B16, B17, B18, B26, B28, B29, B32.
- **15 continuam, provavelmente continuam ou não foram verificados:** B01, B02, B03, B04, B12, B19, B20, B21, B22, B23, B24, B25, B27, B30, B31.

**B01**, **B03** e **B19** já estão corrigidos no ramo `local/2.20.2-fixes` e em uso na porta 9001. Os próximos que eu faria são os menores, **B24 e B20** (nome do token). São mudanças localizadas e continuam na 2.21. A correção do B03 também resolveu a margem perdida do B24; falta o caso de mín/máx. O B02 é o mais caro para quem perde trabalho, mas mexe no núcleo da sincronização: pede investigação antes. Cada correção leva um E2E com Playwright, como o do padding.

## Bugs confirmados

Ordenados por gravidade dentro de cada origem. "Interface" quer dizer que reproduzi clicando; "API" quer dizer só por plugin ou MCP.

### Interface

| # | Bug | Gravidade | Na 2.21 | Contorno | Destino no fork | Issue | Casos |
|---|---|---|---|---|---|---|---|
| B01 | Peça em "preencher" volta a "fixo" quando o principal dela muda (depois de uma troca) ou ao redefinir | perde trabalho | continua | Nada a fazer no Penpot local. Em outro servidor: Depois de trocar a peça de um slot, clicar em "Largura fixa" e em seguida em "Largura 100%". Só o segundo clique não basta. Após redefinir, repor a largura. | **corrigido no Penpot local** | [2](https://github.com/Lucas-BRT/penpot/issues/2) | U10 U11 S5-45 S5-46 S3-060 S7-H19 |
| B02 | Agrupar ou embrulhar camadas no principal apaga textos, cores e trocas das cópias | perde trabalho | continua | Fechar a estrutura de camadas do principal antes de personalizar cópias. | investigar | [3](https://github.com/Lucas-BRT/penpot/issues/3) | U09 S6-29 S6-30 S6D-01..06 S4-51 |
| B03 | Token de padding, gap, margem ou tipografia aplicado na cópia não vira override e some na próxima mudança do principal | perde trabalho | continua (tipografia parece corrigida) | Nada a fazer no Penpot local. Em outro servidor: Digitar antes um valor cru diferente na cópia e só depois aplicar o token. | **corrigido no Penpot local** | [4](https://github.com/Lucas-BRT/penpot/issues/4) | U03 S3-033..039 S4-13 S4-14 S4-31 S4-33 |
| B04 | Trocar de variante perde a cor (ou o tamanho) posta no texto da cópia quando os principais usam token | perde trabalho | continua (nome do token); valor não verificado | Repor a cor do texto depois da troca. | investigar | [5](https://github.com/Lucas-BRT/penpot/issues/5) | U05 S4-03 S4-04 S4-05 S4-06 S4-10 S4-11 S2-079 S2-080 |
| B05 | Token posto depois no principal passa por cima da cor ou do tamanho digitado no texto da cópia | perde trabalho | corrigido na RC1 | Pôr os tokens nos textos do principal antes de ajustar cópias. | esperar a 2.21 | [6](https://github.com/Lucas-BRT/penpot/issues/6) | U06 U06b S3-043 S3-044 |
| B06 | Trocar de variante perde "preencher", margem e posição absoluta das peças internas da cópia | perde trabalho | corrigido na RC1 | Refazer esses ajustes depois da troca. | esperar a 2.21 | [7](https://github.com/Lucas-BRT/penpot/issues/7) | U08 S4-25 S4-26 S4-27 |
| B07 | Sair da página logo após editar o principal cancela a sincronização: as cópias ficam velhas em silêncio | perde trabalho | parece corrigido | Apertar Enter e esperar um instante antes de trocar de página; em scripts, 2 s. Se uma cópia ficou para trás, mexer de novo no principal. | esperar a 2.21 | [8](https://github.com/Lucas-BRT/penpot/issues/8) | U07b S1-111 S6D-10 |
| B08 | Mudar um token não refaz o layout nas outras páginas: o valor muda, a posição e o tamanho não | quebra a cascata em silêncio | parece corrigido | Mudar o token com a página afetada aberta. Se já mudou, abrir a página e desligar e ligar o conjunto de tokens; só abrir não basta. | esperar a 2.21 ou portar o PR oficial 13985 | [9](https://github.com/Lucas-BRT/penpot/issues/9) | U15 S2-064 S2-066 S7-C7 |
| B09 | Mudar um token de margem não muda peças de outras páginas | quebra a cascata em silêncio | parece corrigido | Evitar token de margem (usar padding e gap) ou editar com a página afetada aberta. | esperar a 2.21 ou portar o PR oficial 13985 | [10](https://github.com/Lucas-BRT/penpot/issues/10) | U14 S2-063 S7-H7 |
| B10 | Dois tokens diferentes que ficam com o mesmo valor na mesma peça: só um deles atualiza | quebra a cascata em silêncio | parece corrigido | Passar um dos tokens por um valor temporário diferente e depois pôr o final. | esperar a 2.21 | [11](https://github.com/Lucas-BRT/penpot/issues/11) | U13 S2-057 S2-060 S2-061 |
| B11 | Apagar um token não aplica o valor do mesmo token em outro conjunto ativo | quebra a cascata em silêncio | parece corrigido | Desligar e ligar um conjunto qualquer. | esperar a 2.21 | [12](https://github.com/Lucas-BRT/penpot/issues/12) | S2-054 S2-055 |
| B12 | Renomear um token quebra o mesmo nome nos outros conjuntos (tema escuro deixa de valer) | quebra a cascata em silêncio | provavelmente continua | Renomear em todos os conjuntos que têm o token. | corrigir no fork | [13](https://github.com/Lucas-BRT/penpot/issues/13) | S2-050 |
| B13 | Editar uma cor ou tipografia da biblioteca marca as cópias como alteradas e bloqueia a herança | quebra a cascata em silêncio | corrigido na RC1 | Usar tokens de cor em vez de cores da biblioteca dentro dos componentes. | esperar a 2.21 | [14](https://github.com/Lucas-BRT/penpot/issues/14) | S3-047 S3-048 S3-049 S3-050 S8-04 S8-06 |
| B14 | Tamanho, margem e alinhamento dos filhos de uma grade não chegam às cópias | quebra a cascata em silêncio | corrigido na RC1 | Usar flex nos componentes em vez de grade. | esperar a 2.21 | [15](https://github.com/Lucas-BRT/penpot/issues/15) | U21 S1-098 S1-099 S1-100 S7-F7..F10 |
| B15 | Espelhar uma peça não chega às cópias e se perde na troca de variante | quebra a cascata em silêncio | corrigido na RC1 | Ter um ícone próprio para cada lado em vez de espelhar. | esperar a 2.21 | [16](https://github.com/Lucas-BRT/penpot/issues/16) | U18 S1-086 S1-106 S1-107 S4-24 S4-35 |
| B16 | Token na posição X/Y de uma peça interna some da cópia quando ela é movida | quebra a cascata em silêncio | parece corrigido | Não usar token de posição: usar flex com padding e gap. | esperar a 2.21 | [17](https://github.com/Lucas-BRT/penpot/issues/17) | U25 S2-015 |
| B17 | Arquivo que usa tokens de uma biblioteca fica com o valor antigo se o token mudou enquanto ele estava fechado, sem aviso | quebra a cascata em silêncio | parece corrigido | Ao abrir o arquivo, desligar e ligar um conjunto de tokens. | esperar a 2.21 | [18](https://github.com/Lucas-BRT/penpot/issues/18) | S8-16 |
| B18 | Um Ctrl+Z depois de ligar um conjunto de tokens desfaz as cores, mas o conjunto continua ligado | exige ajuste manual | parece corrigido | Desligar o conjunto no painel em vez de desfazer. | esperar a 2.21 | [19](https://github.com/Lucas-BRT/penpot/issues/19) | U23 S9-14 |
| B19 | O nome do token de gap não chega às cópias (o valor chega), e pôr um gap cru por script não solta o token | incômodo | continua | Nada a fazer no Penpot local. Em outro servidor: Nada a fazer pelos valores: eles seguem o principal. Em script, soltar o token antes de pôr valor cru. | **corrigido no Penpot local** | [20](https://github.com/Lucas-BRT/penpot/issues/20) | U01 U02 S0-02 S12-07 S2-030 S2-068 S2-071 S3-067 |
| B20 | O nome dos tokens de maiúsculas e de sublinhado não chega às cópias (o valor chega) | incômodo | continua | Nada a fazer: o valor segue o principal. | corrigir no fork | [21](https://github.com/Lucas-BRT/penpot/issues/21) | U22 S2-034 S2-035 |
| B21 | Altura errada (61,5 em vez de 60) quando o padding novo é maior que a altura antiga | incômodo | provavelmente continua | Subir o padding em passos ou mexer de novo no layout. | investigar | [22](https://github.com/Lucas-BRT/penpot/issues/22) | U20 S2-005 S2-029 S2-038 S2-051 S2-070 S2-086 |
| B33 | Duas abas na mesma página: a medida do texto feita por uma se mistura com um movimento não salvo da outra e o texto fica preso em 1×1 | quebra em silêncio | não verificado | Não editar por API a página que outra aba tem aberta. | **corrigido no local** (2.20.2-local2, commit 1ce400bb83, no fork) | sem issue | U37 |

### Só por API/MCP

| # | Bug | Gravidade | Na 2.21 | Contorno | Destino no fork | Issue | Casos |
|---|---|---|---|---|---|---|---|
| B22 | API: pôr uma cópia dentro do próprio principal é recusado em silêncio e deixa o arquivo inválido | perde trabalho | provavelmente continua | Não fazer isso em scripts; rodar `validate()` depois de mudar estrutura. | corrigir no fork | [23](https://github.com/Lucas-BRT/penpot/issues/23) | S5D-02..08 S5D-11 |
| B23 | API: criar variantes com o principal em outra página não faz nada ou deixa o arquivo inválido | perde trabalho | provavelmente continua | Abrir a página do principal antes. | corrigir no fork | [24](https://github.com/Lucas-BRT/penpot/issues/24) | S6D-16 S4-71 |
| B24 | Nome do token na raiz da cópia some (margem) ou chega sem o valor (mín/máx) | quebra a cascata em silêncio | continua | Aplicar margem em cópias pelo menu do token; não pôr token de mín/máx na raiz do principal. | corrigir no fork | [25](https://github.com/Lucas-BRT/penpot/issues/25) | S7-D10 S2-075 S7-H8 U16b |
| B25 | API: renomear um token não atualiza quem o usa | quebra a cascata em silêncio | provavelmente continua | Renomear pelo painel de tokens. | corrigir no fork | [26](https://github.com/Lucas-BRT/penpot/issues/26) | S2-047 S2-048 |
| B26 | API: mudar o valor de um token não atualiza as peças | quebra a cascata em silêncio | parece corrigido | Desligar e ligar o conjunto depois de mudar o valor. | esperar a 2.21 | [27](https://github.com/Lucas-BRT/penpot/issues/27) | S2-052 |
| B27 | API: aplicar token em peça de outra página não faz nada e não avisa | quebra a cascata em silêncio | provavelmente continua | Abrir a página antes e conferir `shape.tokens` depois. | corrigir no fork | [28](https://github.com/Lucas-BRT/penpot/issues/28) | S2-076 |
| B28 | Trocar a variante de uma peça aninhada arrasta a troca e a cor feitas no principal de fora | exige ajuste manual | parece corrigido | Refazer a troca do ícone depois. | esperar a 2.21 | [29](https://github.com/Lucas-BRT/penpot/issues/29) | S4-50 |
| B29 | Passar o principal de flex para grade embaralha os filhos nas cópias | exige ajuste manual | parece corrigido | Definir flex ou grade antes de criar cópias. | esperar a 2.21 | [30](https://github.com/Lucas-BRT/penpot/issues/30) | S1-104 S6D-11 S6D-12 S7-F15 |
| B30 | API: chamar applyToken duas vezes remove o token | incômodo | provavelmente continua | Conferir `shape.tokens` antes de chamar. | corrigir no fork | [31](https://github.com/Lucas-BRT/penpot/issues/31) | U30 S0-03 |
| B31 | API: instanciar um componente apagado devolve uma peça quebrada em vez de erro | incômodo | não verificado | Conferir antes se o componente ainda está em `library.components`. | corrigir no fork | [32](https://github.com/Lucas-BRT/penpot/issues/32) | S6-45 |
| B32 | API: `isVariantHead()` devolve falso em cópias de variantes de biblioteca | incômodo | parece corrigido | Usar `copia.component().isVariant()`. | esperar a 2.21 | [33](https://github.com/Lucas-BRT/penpot/issues/33) | S8-09 |

O bug do **padding por lado** (issue 1) já está corrigido no seu frontend local. O E2E `e2e/padding.py` falha no oficial e passa no nosso, ao vivo e depois de recarregar.

Os bugs B01, B03 e B19 estão corrigidos no frontend **e no backend** locais. O backend é necessário: ele recalcula as marcas de override ao salvar, e sem a correção o token some ao recarregar. Rodei os casos nas duas versões (`versoes.py`): os que falhavam por esses bugs passam e nenhum passou a falhar.

## Funções do Figma que faltam

Por impacto em quem monta telas com peças. Contornos com caso foram testados.

| # | Função | No Penpot 2.20.2 | Contorno | Impacto | Casos |
|---|---|---|---|---|---|
| F01 | Editar uma propriedade da peça interna direto pelo componente de fora | não existe; previsto | Selecionar a peça interna com Ctrl+clique | Alto | F-07 F-08 F-09 |
| F02 | Slot livre: colocar uma peça nova dentro de uma cópia | não existe | Peça "Slot" trocada por outro componente (o B01, que a encolhia, está corrigido no local) | Alto | F-05 F-06 |
| F03 | Redefinir uma única propriedade da cópia | não existe | Nenhum bom: repor o valor não volta a herdar. Redefinir tudo e refazer o resto | Alto | F-19 F-20 F-21 |
| F04 | Editar de uma vez camadas iguais de várias variantes | parcial | Montar as variantes sobre uma mesma peça de base | Alto | F-14 |
| F05 | Propriedade booleana (mostrar ou esconder camada) | não existe; previsto | Esconder a camada na cópia, ou variante true/false, que vira chave no painel | Alto | F-02 F-03 |
| F06 | Tema por quadro (claro e escuro lado a lado) | só o arquivo inteiro | Variante "Tema" com tokens próprios | Alto | F-10 |
| F07 | Lista de peças preferidas ao trocar uma instância | parcial | Agrupar por caminho no nome (`Icon / ...`) | Alto | leitura do código |
| F08 | Aceitar atualização de biblioteca por componente | só a biblioteca inteira | Congelar um arquivo de biblioteca por versão | Alto | S8-03 |
| F09 | Ramificação (branching) | não existe; previsto para 2.22 | Versão salva ou arquivo duplicado, sem mesclagem | Alto para bibliotecas | S9-24 S9-31 |
| F10 | Interações do principal valerem nas cópias | não existe | Refazer a interação em cada cópia | Médio | F-15 F-16 |
| F11 | Componentes interativos ("trocar para" outra variante) | não existe; previsto | Quadros duplicados ou sobreposições no protótipo | Médio | F-17 |
| F12 | Propriedade de texto no painel | não existe; previsto | Editar o texto direto na cópia; resiste a mudanças do principal | Médio | F-04 |
| F13 | Visibilidade ligada a variável | não existe | Variante, ou token de opacidade 0 (o espaço continua ocupado) | Médio | F-12 F-13 |
| F14 | Cortar texto com reticências ou limitar linhas | não existe | Caixa de largura fixa com corte, sem "…" | Médio | F-24 |
| F15 | Ligar componente ao código / token no CSS gerado | não existe | Anotação do componente com o nome no código | Médio | F-25 F-26 |
| F16 | Publicar só parte da biblioteca | não existe | Prefixo `_` nos nomes internos | Médio | leitura do código |
| F17 | Biblioteca usada por outra equipe | não existe | Exportar e importar uma cópia | Médio | S9-32 |
| F18 | Análise de uso da biblioteca | parcial | Script que conta cópias por componente | Baixo | F-28 |
| F19 | Escopo de variável escolhido por quem cria | só por tipo | Convenção de nome (`texto.*`, `fundo.*`) | Baixo | leitura do código |
| F20 | Estilos de efeito e de grade | parcial | Token de sombra | Baixo | F-27 |
| F21 | Seções no quadro de trabalho | não existe | Páginas e quadros grandes | Baixo | leitura do código |

## Limitações de projeto

Atrapalham, mas são regras do Penpot ou estão documentadas. Não abri issue.

| Comportamento | Observação | Casos |
|---|---|---|
| Mudar um lado do padding, um canto do raio ou um dado do contorno trava o grupo inteiro na cópia | Grupos de override são grossos por projeto. Em texto, a 2.21 separa por estilo. | S3-002..015 S3-019..025 S3-030 |
| Trocar de variante perde o ajuste quando as duas variantes têm valores diferentes naquele atributo | Regra escrita no código. Deixe iguais nas variantes os atributos que as cópias costumam ajustar. | S4-08 |
| Trocar de variante perde o tamanho fixo posto na cópia | Na 2.21, o tamanho da cópia fica se as duas variantes têm o mesmo tamanho. | S4-22 S4-34 S4-36 |
| Trocar uma peça por outra (fora de variantes) pela interface perde texto, tamanho e "oculto" | Só o que é posição e layout fica. Atenção: na 2.21, a troca pela API também passa a perder. | S5-14 S5-15 |
| Mín/máx é ignorado em peças com "ajustar ao conteúdo" | Corrigido na 2.21 (lido no código). Ponha o mín/máx num filho em "preencher". | S7-D3 S7-D4 S7-D7 S7-D8 |
| Mín/máx e margem da raiz do principal não chegam às cópias | Tratados como posicionamento de cada cópia. | S1-101 S7-D9 |
| Interações não sincronizam | Ver F10. | S1-095 F-15 F-16 |
| `library.components` lista só a primeira variante de cada conjunto | Filtro proposital, sem aviso na documentação. Use `variants.variantComponents()`. | S4-75 |

## Não reproduzidos

| Suspeita | O que aconteceu | Casos |
|---|---|---|
| Componente conter a si mesmo e travar o arquivo | O ciclo é recusado. O problema real é o arquivo inválido depois da recusa (B22). | S5D |
| Duplicar uma página com o principal criar dois principais | Erro do meu teste, corrigido; passa. | S9-27 |
| Variante continuar inválida depois de corrigir o nome | Erro do meu teste: o nome precisa ser `propriedade=valor`. Assim funciona. | S4-64 |
| Interface travar com muitas cópias | 500 cópias atualizam em 1,1 a 1,9 s, com uma pausa de 1,2 s. | S10 |

## Como foi testado

- **Confirmação:** cada falha rodou pelo menos duas vezes, em arquivos novos, e foi relida depois de recarregar. A repetição usou espera 2,5 vezes maior.
- **Verificação adversarial:** um agente separado tentou derrubar cada falha lendo o código. Reclassificou oito grupos como regra do Penpot e achou erros em meus testes, que corrigi; o relatório está em `verificacao.md`.
- **2.21:** 22 testes unitários iguais na 2.20.2, na RC1 e no `develop` (`develop.md`). Nenhum teste ao vivo na 2.21.
- **Interface:** `e2e/interface.py`, nos frontends oficial e nosso. Os resultados estão em `e2e/interface-oficial.txt` e `e2e/interface-nosso.txt`.
- **Seu projeto:** nenhum teste abriu o arquivo do usuário. O backup do banco de antes do QA está em `backup/penpot-antes-qa.dump`.

## O que não foi coberto

- **Rotas de performance em arquivos gigantes** (oficiais 13049, 13468, 12060): só medi até 500 cópias.
- **Deslocamentos em componentes aninhados complexos** (oficiais 12206, 10806): as issues não trazem receita, e nenhum dos meus casos aninhados mostrou isso.
- **Escala proporcional soltar tokens** (oficial 13121) e **conexão do MCP self-hosted** (oficiais 12003, 12885).
- **Penpot 2.21 ao vivo:** não há imagem Docker da RC1. O que digo sobre ela vem de testes unitários ou de leitura.
- **Outros navegadores:** tudo rodou no Firefox.
- **Contornos:** testei os de B01, B03, B20, B09 e B28, e o de desligar e ligar o conjunto de tokens. Os outros são o caminho que os controles usam ou vêm da leitura do código.
