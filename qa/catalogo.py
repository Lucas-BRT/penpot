"""Gera CATALOGO.md a partir de bugs.py, dos resultados (juntar.A), das pistas e de issues.json (id -> numero da issue)."""
import json,os,re,collections
from bugs import B,S,M
from juntar import A
I=json.load(open('issues.json')) if os.path.exists('issues.json') else {}
ult=lambda k:A[k][-1]; ok=lambda c:c['st']=='OK' and c.get('st_reload','OK')=='OK'
# destino no fork: o que fazer com cada bug
D={'B01':'corrigir no fork','B02':'investigar','B03':'corrigir no fork','B04':'investigar','B07':'corrigir no fork','B08':'corrigir no fork','B13':'corrigir no fork','B18':'corrigir no fork','B23':'investigar','B24':'corrigir no fork','B25':'corrigir no fork','B26':'corrigir no fork','B28':'corrigir no fork','B29':'corrigir no fork','B30':'corrigir no fork','B09':'esperar a 2.21 ou portar o PR oficial 13985','B10':'esperar a 2.21 ou portar o PR oficial 13985'}
LOCAL={'B01','B03','B07'} # corrigidos no ramo local/2.20.2-fixes, em uso na 9001
for x in B:
    if x['id'] in LOCAL: D[x['id']]='**corrigido no Penpot local**'; x['pt_c']='Nada a fazer no Penpot local. Em outro servidor: '+x['pt_c']
G=[ # lacunas por impacto no fluxo modular: (nome, situacao, contorno, impacto, casos)
('Editar uma propriedade da peça interna direto pelo componente de fora','não existe; previsto','Selecionar a peça interna com Ctrl+clique','Alto','F-07 F-08 F-09'),
('Slot livre: colocar uma peça nova dentro de uma cópia','não existe','Peça "Slot" trocada por outro componente (o B01, que a encolhia, está corrigido no local)','Alto','F-05 F-06'),
('Redefinir uma única propriedade da cópia','não existe','Nenhum bom: repor o valor não volta a herdar. Redefinir tudo e refazer o resto','Alto','F-19 F-20 F-21'),
('Editar de uma vez camadas iguais de várias variantes','parcial','Montar as variantes sobre uma mesma peça de base','Alto','F-14'),
('Propriedade booleana (mostrar ou esconder camada)','não existe; previsto','Esconder a camada na cópia, ou variante true/false, que vira chave no painel','Alto','F-02 F-03'),
('Tema por quadro (claro e escuro lado a lado)','só o arquivo inteiro','Variante "Tema" com tokens próprios','Alto','F-10'),
('Lista de peças preferidas ao trocar uma instância','parcial','Agrupar por caminho no nome (`Icon / ...`)','Alto','leitura do código'),
('Aceitar atualização de biblioteca por componente','só a biblioteca inteira','Congelar um arquivo de biblioteca por versão','Alto','S8-03'),
('Ramificação (branching)','não existe; previsto para 2.22','Versão salva ou arquivo duplicado, sem mesclagem','Alto para bibliotecas','S9-24 S9-31'),
('Interações do principal valerem nas cópias','não existe','Refazer a interação em cada cópia','Médio','F-15 F-16'),
('Componentes interativos ("trocar para" outra variante)','não existe; previsto','Quadros duplicados ou sobreposições no protótipo','Médio','F-17'),
('Propriedade de texto no painel','não existe; previsto','Editar o texto direto na cópia; resiste a mudanças do principal','Médio','F-04'),
('Visibilidade ligada a variável','não existe','Variante, ou token de opacidade 0 (o espaço continua ocupado)','Médio','F-12 F-13'),
('Cortar texto com reticências ou limitar linhas','não existe','Caixa de largura fixa com corte, sem "…"','Médio','F-24'),
('Ligar componente ao código / token no CSS gerado','não existe','Anotação do componente com o nome no código','Médio','F-25 F-26'),
('Publicar só parte da biblioteca','não existe','Prefixo `_` nos nomes internos','Médio','leitura do código'),
('Biblioteca usada por outra equipe','não existe','Exportar e importar uma cópia','Médio','S9-32'),
('Análise de uso da biblioteca','parcial','Script que conta cópias por componente','Baixo','F-28'),
('Escopo de variável escolhido por quem cria','só por tipo','Convenção de nome (`texto.*`, `fundo.*`)','Baixo','leitura do código'),
('Estilos de efeito e de grade','parcial','Token de sombra','Baixo','F-27'),
('Seções no quadro de trabalho','não existe','Páginas e quadros grandes','Baixo','leitura do código')]
LIM=[ # comportamento de projeto: atrapalha, mas nao e bug aberto
('Mudar um lado do padding, um canto do raio ou um dado do contorno trava o grupo inteiro na cópia','Grupos de override são grossos por projeto. Em texto, a 2.21 separa por estilo.','S3-002..015 S3-019..025 S3-030'),
('Trocar de variante perde o ajuste quando as duas variantes têm valores diferentes naquele atributo','Regra escrita no código. Deixe iguais nas variantes os atributos que as cópias costumam ajustar.','S4-08'),
('Trocar de variante perde o tamanho fixo posto na cópia','Na 2.21, o tamanho da cópia fica se as duas variantes têm o mesmo tamanho.','S4-22 S4-34 S4-36'),
('Trocar uma peça por outra (fora de variantes) pela interface perde texto, tamanho e "oculto"','Só o que é posição e layout fica. Atenção: na 2.21, a troca pela API também passa a perder.','S5-14 S5-15'),
('Mín/máx é ignorado em peças com "ajustar ao conteúdo"','Corrigido na 2.21 (lido no código). Ponha o mín/máx num filho em "preencher".','S7-D3 S7-D4 S7-D7 S7-D8'),
('Mín/máx e margem da raiz do principal não chegam às cópias','Tratados como posicionamento de cada cópia.','S1-101 S7-D9'),
('Interações não sincronizam','Ver F10.','S1-095 F-15 F-16'),
('`library.components` lista só a primeira variante de cada conjunto','Filtro proposital, sem aviso na documentação. Use `variants.variantComponents()`.','S4-75')]
NR=[('Componente conter a si mesmo e travar o arquivo','O ciclo é recusado. O problema real é o arquivo inválido depois da recusa (B24).','S5D'),
('Duplicar uma página com o principal criar dois principais','Erro do meu teste, corrigido; passa.','S9-27'),
('Variante continuar inválida depois de corrigir o nome','Erro do meu teste: o nome precisa ser `propriedade=valor`. Assim funciona.','S4-64'),
('Interface travar com muitas cópias','500 cópias atualizam em 1,1 a 1,9 s, com uma pausa de 1,2 s.','S10')]
o=[]; w=o.append
tot=len(A); falh=[k for k in A if not ok(ult(k))]
sit=collections.Counter('continua' if x['sit'].startswith('continua') else x['sit'].split(' (')[0] for x in B)
w('# Catálogo de QA: design modular no Penpot 2.20.2\n')
w(f"Testei {tot} casos no Penpot local, mais {len(U:=json.load(open('e2e/resumo.json')))} pela interface com Playwright. São **{len(B)} bugs confirmados** e **{len(G)} funções do Figma que faltam ou são parciais**.\n")
w('**O fluxo modular funciona, com cuidados.** No teste de manutenção (Button → Toolbar → Card → Tela), 14 de 15 tarefas saíram sem nenhum ajuste manual. A que falhou, trocar a variável de gap (B07), passa agora com a correção local.\n')
w('## Regras práticas para trabalhar hoje\n')
for t in ['**Aperte Enter depois de editar um principal e só então troque de página.** Clicar direto em outra página deixa cópias velhas, sem aviso (B19).',
 '**Feche a estrutura do principal antes de personalizar cópias.** Agrupar ou embrulhar camadas depois apaga textos, cores e trocas (B02).',
 '**Troca de variante:** confira cor de texto, "preencher" e margens internas depois de trocar (B04, B06).',
 '**Já não precisa de cuidado no Penpot local:** slot em "Largura 100%" (B01), token aplicado numa cópia (B03) e nome do token de gap (B07).',
 '**Token de tipografia ou decoração numa cópia:** ao trocar de variante, o valor fica, mas o nome do token some. Aplique o token de novo (S4-13, S4-14).',
 '**Depois de mudar uma variável de espaço ou tamanho, abra cada página que a usa e desligue e ligue o conjunto de tokens.** Só a página aberta refaz o layout (B09, B10).',
 '**Não deixe dois tokens com o mesmo valor na mesma peça** na hora de mudar um deles (B11).',
 '**Use tokens de cor, não cores da biblioteca,** dentro de componentes (B14).',
 '**Prefira flex a grade** nos componentes (B15, B22), e padding e gap a margem e posição X/Y (B10, B17).',
 '**Scripts pela API/MCP:** abra a página da peça antes de agir, espere 2 s antes de trocar de página (B19), confira `shape.tokens` antes de `applyToken` e rode `validate()` no fim (B24 a B30).']: w(f'- {t}')
w('\n## Recomendação\n')
c21=[x for x in B if x['sit']=='corrigido na RC1']; p21=[x for x in B if x['sit'].startswith('parece corrigido')]; cont=[x for x in B if x not in c21 and x not in p21]
w(f"**Esperar a 2.21 para o que ela já resolve e corrigir no fork o que continua.** A tag oficial `2.21.0-RC1` saiu em 28/12, ainda sem imagem Docker. Dos {len(B)} bugs:\n")
w(f"- **{len(c21)} estão corrigidos nela, com teste:** {', '.join(x['id'] for x in c21)}.")
w(f"- **{len(p21)} parecem corrigidos no `develop`,** só por leitura do código: {', '.join(x['id'] for x in p21)}.")
w(f"- **{len(cont)} continuam, provavelmente continuam ou não foram verificados:** {', '.join(x['id'] for x in cont)}.\n")
w('**B01**, **B03** e **B07** já estão corrigidos no ramo `local/2.20.2-fixes` e em uso na porta 9001. Os próximos que eu faria são os menores, **B18 e B08** (nome do token). São mudanças localizadas e continuam na 2.21. A correção do B03 também resolveu a margem perdida do B18; falta o caso de mín/máx. O B02 é o mais caro para quem perde trabalho, mas mexe no núcleo da sincronização: pede investigação antes. Cada correção leva um E2E com Playwright, como o do padding.\n')
w('## Bugs confirmados\n')
w('Ordenados por gravidade dentro de cada origem. "Interface" quer dizer que reproduzi clicando; "API" quer dizer só por plugin ou MCP.\n')
for via,t in (('UI','Interface'),('API','Só por API/MCP')):
    w(f'### {t}\n'); w('| # | Bug | Gravidade | Na 2.21 | Contorno | Destino no fork | Issue | Casos |'); w('|---|---|---|---|---|---|---|---|')
    for x in B:
        if x['via']==via: w(f"| {x['id']} | {x['pt']} | {S[x['sev']]} | {x['sit']} | {x['pt_c']} | {D.get(x['id'],'esperar a 2.21')} | {('['+str(I[x['id']])+'](https://github.com/Lucas-BRT/penpot/issues/'+str(I[x['id']])+')') if x['id'] in I else '–'} | {x['casos']} |")
    w('')
w('O bug do **padding por lado** (issue 1) já está corrigido no seu frontend local. O E2E `e2e/padding.py` falha no oficial e passa no nosso, ao vivo e depois de recarregar.\n')
w('Os bugs B01, B03 e B07 estão corrigidos no frontend **e no backend** locais. O backend é necessário: ele recalcula as marcas de override ao salvar, e sem a correção o token some ao recarregar. Rodei os casos nas duas versões (`versoes.py`): os que falhavam por esses bugs passam e nenhum passou a falhar.\n')
w('## Funções do Figma que faltam\n'); w('Por impacto em quem monta telas com peças. Contornos com caso foram testados.\n'); w('| # | Função | No Penpot 2.20.2 | Contorno | Impacto | Casos |'); w('|---|---|---|---|---|---|')
for i,g in enumerate(G): w(f"| F{i+1:02d} | "+' | '.join(g)+' |')
w('\n## Limitações de projeto\n'); w('Atrapalham, mas são regras do Penpot ou estão documentadas. Não abri issue.\n'); w('| Comportamento | Observação | Casos |'); w('|---|---|---|')
for l in LIM: w('| '+' | '.join(l)+' |')
w('\n## Não reproduzidos\n'); w('| Suspeita | O que aconteceu | Casos |'); w('|---|---|---|')
for l in NR: w('| '+' | '.join(l)+' |')
w('\n## Como foi testado\n')
w('- **Confirmação:** cada falha rodou pelo menos duas vezes, em arquivos novos, e foi relida depois de recarregar. A repetição usou espera 2,5 vezes maior.\n- **Verificação adversarial:** um agente separado tentou derrubar cada falha lendo o código. Reclassificou oito grupos como regra do Penpot e achou erros em meus testes, que corrigi; o relatório está em `verificacao.md`.\n- **2.21:** 22 testes unitários iguais na 2.20.2, na RC1 e no `develop` (`develop.md`). Nenhum teste ao vivo na 2.21.\n- **Interface:** `e2e/interface.py`, nos frontends oficial e nosso. Os resultados estão em `e2e/interface-oficial.txt` e `e2e/interface-nosso.txt`.\n- **Seu projeto:** nenhum teste abriu o arquivo do usuário. O backup do banco de antes do QA está em `backup/penpot-antes-qa.dump`.\n')
w('## O que não foi coberto\n')
for t in open('nao-coberto.md').read().strip().split('\n'): w(t)
open('CATALOGO.md','w').write(re.sub(r'\bB(\d\d)\b',lambda m:M[m.group(0)],'\n'.join(o))+'\n')
usados=set()
pre=''
for x in list(B): 
    for m in re.finditer(r'(S\d+D?|F|U)(-?)([A-Z]?\d+[a-z]?)(?:\.\.(?:[A-Z]?)(\d+))?',x['casos']): usados.add(m.group(1)+m.group(2)+m.group(3))
print('casos',tot,'falhas',len(falh),'| corrigidos',len(c21),'parecem',len(p21),'continuam',len(cont)); 
