# QA e instalação local do Penpot 2.21 modificado

Documentação, testes e scripts da branch [`local/2.21-rc1`](../../tree/local/2.21-rc1), que tem o código (2.21 RC1 oficial + 41 commits). Esta branch não tem histórico em comum com o Penpot: guarda só o material de apoio.

| Onde | O que é |
|---|---|
| `qa/CATALOGO.md` | **Comece aqui.** Resultado de cada bug e função, limites, mudanças em relação à 2.20.2 |
| `qa/LEIA-ME.md`, `qa/casos/`, `qa/q.js`, `qa/rodarp.py` | 690 casos pela API de plugins, como escrever e rodar |
| `qa/e2e/interface.py`, `qa/e2e/novo.sh` | 54 casos de navegador (Playwright): `./novo.sh PORTA FILAS` |
| `qa/e2e/comparar_projeto.py` | Compara um arquivo entre duas versões (`ARQUIVO=<id>`) |
| `qa/resultados/` | Resultados brutos; `2.21-l6.json` é o da API na 2.21 |
| `qa/qa_modular_test.cljc` | Testes de código da investigação; vai em `common/test/common_tests/logic/` |
| `rc1/` | Gera pacotes e imagens, sobe o servidor de teste (9003) e roda as suítes |
| `backend-corrigido/`, `frontend-corrigido/` | Como as imagens da 2.20.2 corrigida foram montadas |
| `docker-compose.exemplo.yaml` | Instalação em uso, com senhas e chaves trocadas por `TROQUE_AQUI` |

## Restaurar em outra máquina

1. Copie esta pasta para `~/Projects/penpot-local` e a branch de código para `~/Projects/penpot-rc1` (os scripts usam esses caminhos).
2. Gere os pacotes e as imagens com `rc1/bundle.sh` e `rc1/imagem.sh`.
3. Copie o compose de exemplo para `docker-compose.yaml` e preencha os `TROQUE_AQUI`.
4. Os testes de navegador e de API usam `agente/estado.json`, a sessão de login salva pelo Playwright, e IDs de equipe e de arquivo do servidor original (`T` e `REF`). Troque pelos seus.

Não estão aqui, de propósito: senhas, sessão de login, backups do banco e arquivos de design.
