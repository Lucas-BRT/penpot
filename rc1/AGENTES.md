# Regras comuns para os agentes (Penpot 2.21 RC1, fork local)

**Seu espaço:** só `~/Projects/penpot-wN` (branch `agente/N`). Não edite outras worktrees, nem nada em `~/Projects/penpot-local`. Não rode navegador, docker, nem servidores: só `~/Projects/penpot-local/rc1/dev.sh N ...` (leia o cabeçalho do script). Não use `dev.sh ... desliga|pausa`, não faça `git push`, `pull`, `rebase`, nem mexa em `git config`. Nada de rede externa.

**Ciclo por item** (um item = um bug ou uma função = um commit):
1. Leia a causa em `~/Projects/penpot-local/qa/verificacao.md` (linhas citadas são da 2.20.2; procure o equivalente na RC1) e o contexto em `~/Projects/penpot-local/qa/CATALOGO.md`. Há exemplos de teste em `~/Projects/penpot-local/qa/qa_modular_test.cljc`. O código da RC1 mudou muito: confirme a causa no código atual, não confie na descrição.
2. Escreva o teste ANTES e veja falhar pelo motivo certo. Se já passar na RC1, prove que o teste exercita o caminho real (o mesmo que a interface ou a API de plugins usa); aí faça commit só do teste.
3. Corrija a causa, no lugar em que o código existente já trata casos parecidos. Menor mudança que resolve; reuse funções; sem abstração "para depois".
4. Rode os testes do item e dos vizinhos (`dev.sh N common NS...`, `dev.sh N fe NS...`). Antes de entregar, rode as suítes inteiras do que você mexeu. Compilador do frontend leva ~1 min na primeira vez; depois segundos.
   Se `fe` disser BATERIA EM ANDAMENTO, siga com o próximo item no `common` e volte depois; não fique esperando parado.
5. Formate e faça lint só dos arquivos que mudou: `dev.sh N sh "cd frontend && cljfmt check ARQS"` / `clj-kondo --lint ARQS` (veja `package.json` de cada módulo para os comandos do projeto).

**Testes:** em inglês, um `deftest` por comportamento, registrados no `runner` do módulo (common e frontend). Leia `AGENTS.md` na raiz e as memórias que ele indicar para o módulo em que mexer.

**Commit:** inglês, `:bug: Fix ...` ou `:sparkles: Add ...` no estilo de `git log`, corpo curto com o problema e o porquê da solução, e no fim exatamente:

    AI-assisted-by: claude-opus-5-6
    Signed-off-by: LucasBRT <SEU_EMAIL>

(nada de Co-Authored-By). Nada de nomes do projeto do usuário, só nomes genéricos (Button, Card, Icon).

**Regra de produto:** a cópia SEMPRE herda do principal o que ela não alterou; o que ela alterou fica. Nome do token e valor andam juntos.

**Entrega (sua mensagem final):** por item: commit, causa real na RC1, o que mudou (arquivo:linha), testes que falhavam e passam, resultado das suítes inteiras (números), roteiro de interface em 2 ou 3 passos para eu escrever o teste Playwright, e o que você NÃO conseguiu verificar. Se um item exigir afrouxar validação ou tiver risco de estragar arquivos, pare nele e explique, em vez de improvisar.
