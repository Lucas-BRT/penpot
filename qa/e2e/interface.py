#!/usr/bin/env python3
"""S11: bugs confirmados, com a acao decisiva feita pela INTERFACE (Playwright, Penpot real).
Uso: interface.py PORTA [ID ...]   9001 = nosso frontend; 9002 = oficial 2.20.2.
Cada caso devolve [(nome, obtido, esperado)]; nomes com 'controle' provam que a acao aconteceu."""
import sys, os, re, io, base64; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import *
from PIL import Image
C = []
def caso(ident, titulo):
    def d(f): C.append((ident, titulo, f)); return f
    return d
def J(x): return json.dumps(x)
def escreve(e, campo, valor, i=0):
    x = e.lado.get_by_label(campo, exact=True).nth(i); x = x if x.evaluate("n=>n.tagName") == 'INPUT' else x.locator('input').first
    x.click(); x.fill(str(valor)); x.press('Enter'); e.g.wait_for_timeout(500)
def lab(e, nome):  # botao do painel: a 2.20 usa title, a 2.21 aria-label
    return e.lado.locator(f'[title="{nome}"], [aria-label="{nome}"]').first
def cor(e, ident, hexa): e.sel(ident); escreve(e, 'Color', hexa)
def botao(e, ident, extra=''):  # principal Btn > Label e uma copia solta na mesma pagina
    return e.js("""const p=await q.newPage(); const c=q.comp('Btn',q.button({label:'Ok'})); %s const i=q.inst(c); await q.settle();
return {p:p.id,main:c.mainInstance().id,copy:i.id,ml:q.path(c.mainInstance().id,'Label').id,cl:q.path(i.id,'Label').id}""" % extra, ident)
def par(e, ident, prep=''):  # variantes Default/Hover iguais, com Label e Icone; copia de Default
    return e.js("""const p=await q.newPage(); const f=n=>{const b=q.button({label:'Ok'}); q.rect({parent:b,name:'Icone',w:20,h:20}); return b};
const v=await q.variants('Btn',['State'],[[['Default'],f()],[['Hover'],f()]]); const M=v.main; %s await q.settle(); const i=q.inst(q.s(M.Default).component()); await q.settle();
return {p:p.id,a:M.Default,b:M.Hover,copy:i.id,cl:q.path(i.id,'Label').id,ci:q.path(i.id,'Icone').id}""" % prep, ident)
def troca_variante(e, copia, de, para):
    e.sel(copia); e.lado.get_by_role('combobox').filter(has_text=de).first.click(); e.g.get_by_role('option', name=para).first.click(); e.g.wait_for_timeout(2000)
COPIA = "const x=q.pg(%s).root.children.find(y=>y.isComponentCopyInstance());"
def le(e, ident, code): return e.js("await q.settle(1500); " + code, ident)

@caso('U01', 'token de gap aplicado no principal chega a copia')
def u01(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',20);"); e.sel(r['main']); e.token_menu('base-' + I, 'spacing', I.lower() + '.sp', 'All')  # primeiro All = Gaps
    v = le(e, I, f"return [q.gaps({J(r['main'])}),q.gaps({J(r['copy'])}),q.tk({J(r['main'])},'columnGap'),q.tk({J(r['copy'])},'columnGap')]"); n = I.lower() + '.sp'
    return [('controle: valor na copia', v[1], [20, 20]), ('controle: token no principal', v[2], n), ('token na copia', v[3], n)]
@caso('U02', 'digitar um gap por cima do token solta o token')
def u02(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',20); await q.apply(c.mainInstance(),'sp',['rowGap','columnGap']);")
    e.sel(r['main']); linha = e.lado.get_by_role('button', name='Detach token'); e.foto('u02')
    e.js(f"q.s({J(r['main'])}).flex.columnGap=33", I)
    v = le(e, I, f"return [q.gaps({J(r['main'])})[1],q.tk({J(r['main'])},'columnGap')??null]"); return [('controle: valor digitado', v[0], 33), ('token solto', v[1], None)]
@caso('U03', 'token de padding aplicado na copia fica depois de mudar a cor do principal')
def u03(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',30);"); n = I.lower() + '.sp'; e.sel(r['copy'])
    e._token('base-' + I, 'spacing', n).click(button='right'); e.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('All', exact=True).nth(1).click(); e.g.wait_for_timeout(600); e.camadas()
    a = le(e, I, f"return [q.pads({J(r['copy'])}),q.tk({J(r['copy'])},'paddingTop')]"); cor(e, r['main'], 'ff0000')
    v = le(e, I, f"return [q.fill({J(r['copy'])}),q.pads({J(r['copy'])}),q.tk({J(r['copy'])},'paddingTop')??null]")
    return [('controle: aplicado na copia', a, [[30] * 4, n]), ('controle: cor chegou', v[0], '#ff0000'), ('padding mantido', v[1], [30] * 4), ('token mantido', v[2], n)]
@caso('U05', 'trocar variante mantem a cor posta no texto da copia (principais com token)')
def u05(e, I):
    r = par(e, I, "await q.tok('color','ink','#00aa00'); for(const k of ['Default','Hover']) await q.apply(q.path(M[k],'Label'),'ink',['fill']);")
    e.js(f"q.s({J(r['cl'])}).fills=[{{fillColor:'#ff0000',fillOpacity:1}}]", I); a = le(e, I, f"return q.fill({J(r['cl'])})"); troca_variante(e, r['copy'], 'Default', 'Hover')
    v = le(e, I, COPIA % J(r['p']) + "return [x.component().variantProps.State,q.fill(q.path(x,'Label')),q.tk(q.path(x,'Label'),'fill')??null]")
    return [('controle: cor posta', a, '#ff0000'), ('controle: trocou', v[0], 'Hover'), ('cor mantida', v[1], '#ff0000'), ('sem token do principal', v[2], None)]
def ajuste(e, I, tipo, sec, val, novo, campo, dig, ler, quer):
    r = botao(e, I, f"await q.tok('{tipo}','t','{val}');"); n = I.lower() + '.t'; e.sel(r['cl']); escreve(e, campo, dig); L = lambda k: f"return [{ler % J(r[k])},Object.values(q.s({J(r[k])}).tokens||{{}}).includes('{n}')]"
    a = le(e, I, L('cl')); e.sel(r['ml']); e.token_clica('base-' + I, sec, n); m1 = le(e, I, L('ml')); e.token_valor('base-' + I, sec, n, novo); m, v = le(e, I, L('ml')), le(e, I, L('cl'))
    return [('controle: ajuste da copia', a, [quer[0], False]), ('controle: principal com token', m1, [quer[1], True]), ('controle: principal seguiu o token', m[0], quer[2]), ('copia mantem o ajuste', v[0], quer[0]), ('copia sem o token', v[1], False)]
@caso('U06', 'tamanho de texto digitado na copia; o principal ganha token e o token muda')
def u06(e, I): return ajuste(e, I, 'fontSizes', 'font-size', 22, '18', 'Font Size', 30, 'q.s(%s).fontSize', ['30', '22', '18'])
@caso('U06b', 'cor de texto digitada na copia; o principal ganha token e o token muda')
def u06b(e, I): return ajuste(e, I, 'color', 'color', '#0000ff', '#00ff00', 'Color', 'ff0000', 'q.fill(%s)', ['#ff0000', '#0000ff', '#00ff00'])
def pagina(e, I, espera, enter=True):
    r = e.js("const a=await q.newPage('base'); const c=q.comp('Btn',q.button({label:'Ok'})); await q.settle(); const b=await q.newPage('tela'); const i=q.inst(c); await q.settle(); await q.open(a.id); return {a:a.id,b:b.id,main:c.mainInstance().id,copy:i.id}", I)
    e.sel(r['main']); x = e.lado.get_by_label('Color', exact=True).first; x = x if x.evaluate("n=>n.tagName") == 'INPUT' else x.locator('input').first
    x.click(); x.fill('ff0000'); enter and x.press('Enter'); e.g.wait_for_timeout(espera); e.g.get_by_test_id('page-' + r['b']).click(); e.g.wait_for_timeout(7000)
    v = e.js(f"return [penpot.currentPage.id,q.fill({J(r['main'])}),q.fill({J(r['copy'])})]", I)
    return [('controle: abriu a outra pagina', v[0], r['b']), ('controle: principal mudou', v[1], '#ff0000'), ('copia da outra pagina mudou', v[2], '#ff0000')]
@caso('U07', 'mudar o principal e sair da pagina em seguida')
def u07(e, I): return pagina(e, I, 0)
@caso('U07b', 'digitar no principal e clicar direto na outra pagina, sem Enter')
def u07b(e, I): return pagina(e, I, 0, False)
@caso('U07c', 'controle: mudar o principal, esperar 5 s e sair da pagina')
def u07c(e, I): return pagina(e, I, 5000)
@caso('U08', 'trocar variante mantem o preencher de uma peca interna da copia')
def u08(e, I):
    r = par(e, I); e.sel(r['ci']); lab(e, 'Width 100%').click(); e.g.wait_for_timeout(600); a = le(e, I, f"return q.s({J(r['ci'])}).layoutChild.horizontalSizing"); troca_variante(e, r['copy'], 'Default', 'Hover')
    v = le(e, I, COPIA % J(r['p']) + "return [x.component().variantProps.State,q.path(x,'Icone').layoutChild.horizontalSizing]")
    return [('controle: ficou preencher', a, 'fill'), ('controle: trocou', v[0], 'Hover'), ('preencher mantido', v[1], 'fill')]
@caso('U09', 'agrupar camadas do principal (Ctrl+G) mantem o texto alterado na copia')
def u09(e, I):
    r = botao(e, I); e.js(f"q.s({J(r['cl'])}).characters='Salvar'; await q.settle()", I); e.sel(r['ml']); e.g.keyboard.press('Control+g'); e.g.wait_for_timeout(2500)
    v = le(e, I, f"const m=q.s({J(r['main'])}).children[0],t=q.find({J(r['copy'])},'Label'); return [m.type,q.s({J(r['copy'])}).children[0].type,t&&t.characters]")
    return [('controle: principal agrupou', v[0], 'group'), ('controle: copia agrupou', v[1], 'group'), ('texto da copia mantido', v[2], 'Salvar')]
@caso('U10', 'peca trocada num slot continua em preencher quando o principal dela muda')
def u10(e, I):
    r = e.js("""const p=await q.newPage(); const f=(n,c)=>q.comp(n,q.board({name:n,w:120,h:40,fill:c,flex:{pad:8,h:'fix',v:'fix'}})); const A=f('SlotA-'+q.ID,'#eeeeee'),B=f('SlotB-'+q.ID,'#ddddff'); for(const c of [A,B]) c.mainInstance().resize(120,40);
const h=q.board({name:'Card',flex:{dir:'column',pad:8,h:'fix'}}); h.resize(240,60); const s=q.inst(A,h); q.item(s,{h:'fill'}); const K=q.comp('Card',h); const i=q.inst(K); await q.settle(); return {b:B.mainInstance().id,copy:i.id,slot:i.children[0].id,nome:B.name}""", I)
    e.sel(r['slot']); e.lado.get_by_test_id('component-pill-button').click(); e.g.wait_for_timeout(1000); e.lado.get_by_title(r['nome'], exact=True).last.click(); e.g.wait_for_timeout(2500)
    L = f"const s=q.s({J(r['copy'])}).children[0]; return [s.component().name,s.width,s.layoutChild.horizontalSizing,q.fill(s)]"
    a = le(e, I, L); cor(e, r['b'], 'ff0000'); v = le(e, I, L)
    return [('controle: trocou e preenche', a[:3], [r['nome'], 224, 'fill']), ('controle: cor chegou', v[3], '#ff0000'), ('continua preenchendo', v[1:3], [224, 'fill'])]
@caso('U11', 'redefinir a copia mantem o preencher dela no layout')
def u11(e, I):
    r = e.js("""const p=await q.newPage(); const b=q.button({label:'Ok'}); b.flex.horizontalSizing='fix'; b.resize(100,40); const c=q.comp('Btn',b); const t=q.board({name:'Tela',flex:{dir:'column',pad:8,h:'fix'}}); t.resize(300,100); const i=q.inst(c,t); await q.settle(); return {copy:i.id}""", I)
    e.sel(r['copy']); lab(e, 'Width 100%').click(); e.g.wait_for_timeout(500); cor(e, r['copy'], 'ff0000'); L = f"const s=q.s({J(r['copy'])}); return [q.fill(s),s.layoutChild.horizontalSizing,s.width]"; a = le(e, I, L)
    e.sel(r['copy']); e.g.keyboard.press('Escape'); e.sel(r['copy']); e.g.get_by_test_id('layer-row').get_by_text('Btn', exact=True).first.click(button='right'); e.g.wait_for_timeout(400); e.g.get_by_text('Reset overrides', exact=True).first.click(); e.g.wait_for_timeout(1500); v = le(e, I, L)
    return [('controle: antes', a, ['#ff0000', 'fill', 284]), ('controle: cor voltou', v[0], '#3366ff'), ('continua preenchendo', v[1:], ['fill', 284])]
@caso('U13', 'token de raio e token de espessura com o mesmo valor: mudar a espessura')
def u13(e, I):
    r = botao(e, I, "await q.tok('borderRadius','r',4); await q.tok('borderWidth','w',4); const m=c.mainInstance(); m.strokes=[{strokeColor:'#000000',strokeOpacity:1,strokeStyle:'solid',strokeWidth:1,strokeAlignment:'inner'}]; await q.apply(m,'r',q.R4); await q.apply(m,'w',['strokeWidth']);")
    L = f"const m=q.s({J(r['main'])}); return [m.borderRadiusTopLeft,q.stroke(m)[1]]"; a = le(e, I, L); n = I.lower(); e.token_valor('base-' + I, 'border-radius', n + '.r', '8'); b = le(e, I, L); e.token_valor('base-' + I, 'stroke-width', n + '.w', '8'); v = le(e, I, L)
    return [('controle: antes', a, [4, 4]), ('controle: raio mudou', b[0], 8), ('os dois mudaram', v, [8, 8])]
@caso('U16', 'token de margem na copia fica depois de mudar a cor do principal')
def u16(e, I):
    r = e.js("const p=await q.newPage(); await q.tok('spacing','sp',30); const c=q.comp('Btn',q.button({label:'Ok'})); const t=q.board({name:'Tela',flex:{}}); const i=q.inst(c,t); await q.settle(); return {main:c.mainInstance().id,copy:i.id}", I); n = I.lower() + '.sp'
    e.sel(r['copy']); e._token('base-' + I, 'spacing', n).click(button='right'); e.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('Margin left', exact=True).click(); e.g.wait_for_timeout(600); e.camadas()
    L = f"const x=q.s({J(r['copy'])}); return [x.layoutChild.leftMargin,q.tk(x,'marginLeft')??null,q.fill(x)]"; a = le(e, I, L); cor(e, r['main'], 'ff0000'); v = le(e, I, L)
    return [('controle: aplicado', a[:2], [30, n]), ('controle: cor chegou', v[2], '#ff0000'), ('token mantido', v[:2], [30, n])]
@caso('U16b', 'o mesmo da U16 com o token aplicado pela API')
def u16b(e, I):
    r = e.js("const p=await q.newPage(); await q.tok('spacing','sp',30); const c=q.comp('Btn',q.button({label:'Ok'})); const t=q.board({name:'Tela',flex:{}}); const i=q.inst(c,t); await q.settle(); await q.apply(i.id,'sp',['marginLeft']); await q.settle(); return {main:c.mainInstance().id,copy:i.id}", I); n = I.lower() + '.sp'
    L = f"const x=q.s({J(r['copy'])}); return [x.layoutChild.leftMargin,q.tk(x,'marginLeft')??null,q.fill(x)]"; a = le(e, I, L); cor(e, r['main'], 'ff0000'); v = le(e, I, L)
    return [('controle: aplicado', a[:2], [30, n]), ('controle: cor chegou', v[2], '#ff0000'), ('token mantido', v[:2], [30, n])]
@caso('U22', 'token de maiusculas aplicado no texto do principal chega a copia')
def u22(e, I):
    r = botao(e, I, "await q.tok('textCase','tc','uppercase');"); n = I.lower() + '.tc'; e.sel(r['ml']); e.token_clica('base-' + I, 'text-case', n)
    v = le(e, I, f"return [{J(r['ml'])},{J(r['cl'])}].map(i=>[q.s(i).textTransform,q.tk(i,'textCase')??null])"); return [('controle: principal', v[0], ['uppercase', n]), ('controle: valor na copia', v[1][0], 'uppercase'), ('token na copia', v[1][1], n)]
def fora(e, I, prep, L, antes, depois):
    r = e.js("const a=await q.newPage('aberta'); const b=await q.newPage('fechada'); await q.tok('spacing','sp',10); " + prep + " await q.settle(); await q.open(a.id); return {t:t.id,x:x.id}", I)
    L = L % (J(r['t']), J(r['x'])); a = le(e, I, L); e.token_valor('base-' + I, 'spacing', I.lower() + '.sp', '40'); e.g.wait_for_timeout(5000); v = e.js(L, I)
    return [('controle: antes', a, antes), ('depois, sem abrir a pagina', v, depois)]
@caso('U14', 'mudar token de margem com a pagina da peca fechada')
def u14(e, I): return fora(e, I, "const t=q.board({name:'Tela',flex:{}}); const x=q.rect({parent:t}); await q.apply(x,'sp',['marginTop','marginRight','marginBottom','marginLeft']);", "return [q.s(%s).width,q.s(%s).layoutChild.leftMargin]", [40, 10], [100, 40])
@caso('U15', 'mudar token de padding com a pagina da peca fechada refaz o layout')
def u15(e, I): return fora(e, I, "const t=q.board({name:'Tela',flex:{}}); const x=q.rect({parent:t}); await q.apply(t,'sp',['paddingTop','paddingRight','paddingBottom','paddingLeft']);", "const t=q.s(%s),x=q.s(%s); return [q.pads(t)[3],t.width,x.x-t.x]", [10, 40, 10], [40, 100, 40])
@caso('U18', 'espelhar uma peca do principal (Shift+H) espelha a copia')
def u18(e, I):
    r = botao(e, I); e.sel(r['ml']); e.g.keyboard.press('Shift+H'); e.g.wait_for_timeout(1500); v = le(e, I, f"return [q.s({J(r['ml'])}).flipX,q.s({J(r['cl'])}).flipX].map(Boolean)")
    return [('controle: principal espelhou', v[0], True), ('copia espelhou', v[1], True)]
@caso('U20', 'botao: subir o padding vertical para 20 da a altura certa')
def u20(e, I):
    r = e.js("const p=await q.newPage(); const b=q.board({name:'Btn',flex:{gap:4,pad:[6,12,6,12]}}); q.rect({parent:b,name:'Icone',w:20,h:20}); q.rect({parent:b,name:'Rotulo',w:30,h:17}); await q.settle(); return {b:b.id,h:b.height}", I)
    e.sel(r['b']); escreve(e, 'Vertical padding', 20); v = le(e, I, f"const b=q.s({J(r['b'])}); return [q.pads(b)[0],q.pads(b)[2],b.height]"); return [('controle: antes', r['h'], 32), ('controle: padding', v[:2], [20, 20]), ('altura', v[2], 60)]
@caso('U21', 'preencher num filho de grid do principal chega a copia')
def u21(e, I):
    r = e.js("""const p=await q.newPage(); const b=q.board({name:'Grade',w:200,h:100}); const G=b.addGridLayout(); G.addRow('flex',1); G.addColumn('flex',1); const x=q.rect({name:'Filho',w:20,h:20}); G.appendChild(x,1,1); const c=q.comp('Grade',b); const i=q.inst(c); await q.settle(); return {m:q.path(c.mainInstance().id,'Filho').id,c:q.path(i.id,'Filho').id}""", I)
    e.sel(r['m']); lab(e, 'Width 100%').click(); e.g.wait_for_timeout(800); v = le(e, I, f"return [{J(r['m'])},{J(r['c'])}].map(i=>[q.s(i).layoutChild.horizontalSizing,q.s(i).width])")
    return [('controle: principal', v[0], ['fill', 200]), ('copia', v[1], ['fill', 200])]

@caso('U23', 'ligar um conjunto de tokens e desfazer com um Ctrl+Z')
def u23(e, I):
    r = botao(e, I, "await q.tok('color','c','#0000ff'); const es=q.set('escuro'); await q.tok('color','c','#ff0000',es); if(es.active) es.toggleActive(); await q.wt(400); await q.apply(c.mainInstance(),'c',['fill']);")
    L = f"return [q.L.tokens.sets.find(s=>s.name==='escuro-'+q.ID).active,q.fill({J(r['main'])})]"; a = le(e, I, L); g = e.g
    g.get_by_role('tab', name='Tokens').first.click(); g.wait_for_timeout(500); g.get_by_test_id('tokens-set-item').filter(has_text='escuro-' + I).get_by_role('checkbox').click(); g.wait_for_timeout(1500); b = le(e, I, L)
    e.camadas(); e.sel(r['main']); g.keyboard.press('Control+z'); g.wait_for_timeout(1500); v = le(e, I, L)
    return [('controle: antes', a, [False, '#0000ff']), ('controle: ligou', b, [True, '#ff0000']), ('conjunto e cor voltam juntos', v, [False, '#0000ff'])]
@caso('U25', 'token na posicao x de uma peca interna: o valor muda no principal e na copia')
def u25(e, I):
    r = e.js("const p=await q.newPage(); await q.tok('dimension','d',10); const b=q.board({name:'Solta',w:120,h:60}); const x=q.rect({parent:b,name:'Ico'}); x.x=b.x+5; x.y=b.y+5; await q.apply(x,'d',['x']); await q.settle(); const c=q.comp('Solta',b); const i=q.inst(c); await q.settle(); i.x+=300; i.y+=200; await q.settle(); return {main:c.mainInstance().id,copy:i.id}", I)
    L = f"return [{J(r['main'])},{J(r['copy'])}].map(i=>[Math.round(q.path(i,'Ico').x-q.s(i).x),q.tk(q.path(i,'Ico'),'x')??null])"; a = le(e, I, L); e.token_valor('base-' + I, 'dimensions', I.lower() + '.d', '30'); v = le(e, I, L)
    return [('inicio (informativo)', a, a), ('principal', v[0][0], 30), ('copia', v[1][0], 30)]

@caso('U26', 'mudar uma propriedade de duas copias de uma vez mantem a outra propriedade de cada uma')
def u26(e, I):
    r = e.js("""const p=await q.newPage(); const v=await q.variants('Btn',['State','Size'],[[['Default','S'],q.button({})],[['Default','L'],q.button({})],[['Hover','S'],q.button({})],[['Hover','L'],q.button({})]]); await q.settle();
const a=q.inst(q.s(v.main['Default/S']).component()),b=q.inst(q.s(v.main['Default/L']).component()); await q.settle(); return {p:p.id,a:a.id,b:b.id}""", I)
    e.sel(r['a'], r['b']); e.foto('u26'); e.lado.get_by_role('combobox').filter(has_text='Default').first.click(); e.g.get_by_role('option', name='Hover').first.click(); e.g.wait_for_timeout(2500)
    v = le(e, I, f"return q.pg({J(r['p'])}).root.children.filter(y=>y.isComponentCopyInstance()).map(x=>x.component().variantProps).map(x=>x.State+'/'+x.Size).sort()")
    return [('controle: estado mudou', [x.split('/')[0] for x in v], ['Hover', 'Hover']), ('tamanho mantido', v, ['Hover/L', 'Hover/S'])]
@caso('U27', 'ajustar o conjunto de variantes ao conteudo nao embaralha as variantes')
def u27(e, I):
    r = e.js("const p=await q.newPage(); const v=await q.variants('Btn',['State'],[[['A'],q.button({})],[['B'],q.button({})],[['C'],q.button({})]]); await q.settle(); return {box:v.box}", I)
    L = f"const b=q.s({J(r['box'])}),k=b.children,x0=Math.min(...k.map(c=>c.x)),y0=Math.min(...k.map(c=>c.y)); return k.map(c=>[c.id,Math.round(c.x-x0),Math.round(c.y-y0)])"; a = le(e, I, L); e.sel(r['box'])
    e.lado.get_by_role('button', name='Resize board to fit content').click(); e.g.wait_for_timeout(1500); return [('posicoes relativas', le(e, I, L), a)]

# ---- contornos recomendados no catalogo: devem passar
@caso('K01', 'contorno B01: clicar de novo em Largura 100% depois da troca')
def k01(e, I, fixo=False):
    r = e.js("""const p=await q.newPage(); const f=(n,c)=>q.comp(n,q.board({name:n,w:120,h:40,fill:c,flex:{pad:8,h:'fix',v:'fix'}})); const A=f('SlotA-'+q.ID,'#eeeeee'),B=f('SlotB-'+q.ID,'#ddddff'); for(const c of [A,B]) c.mainInstance().resize(120,40);
const h=q.board({name:'Card',flex:{dir:'column',pad:8,h:'fix'}}); h.resize(240,60); const s=q.inst(A,h); q.item(s,{h:'fill'}); const K=q.comp('Card',h); const i=q.inst(K); await q.settle(); return {b:B.mainInstance().id,copy:i.id,slot:i.children[0].id,nome:B.name}""", I)
    e.sel(r['slot']); e.lado.get_by_test_id('component-pill-button').click(); e.g.wait_for_timeout(1000); e.lado.get_by_title(r['nome'], exact=True).last.click(); e.g.wait_for_timeout(2500)
    n = e.js(f"return q.s({J(r['copy'])}).children[0].id", I); e.sel(n)
    if fixo: lab(e, 'Fix width').click(); e.g.wait_for_timeout(600)
    lab(e, 'Width 100%').click(); e.g.wait_for_timeout(800); L = f"const s=q.s({J(r['copy'])}).children[0]; return [q.fill(s),s.width,s.layoutChild.horizontalSizing]"; a = le(e, I, L); cor(e, r['b'], 'ff0000'); v = le(e, I, L)
    return [('controle: cor chegou', v[0], '#ff0000'), ('continua preenchendo (antes %s)' % a[1:], v[1:], [224, 'fill'])]
@caso('K01b', 'contorno B01: Largura fixa e depois Largura 100%')
def k01b(e, I): return k01(e, I, True)
@caso('K03', 'contorno B03: digitar um padding diferente antes de aplicar o token na copia')
def k03(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',30);"); n = I.lower() + '.sp'; e.sel(r['copy']); escreve(e, 'Vertical padding', 9); escreve(e, 'Horizontal padding', 9)
    e._token('base-' + I, 'spacing', n).click(button='right'); e.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('All', exact=True).nth(1).click(); e.g.wait_for_timeout(600); e.camadas(); cor(e, r['main'], 'ff0000')
    v = le(e, I, f"return [q.fill({J(r['copy'])}),q.pads({J(r['copy'])}),q.tk({J(r['copy'])},'paddingTop')??null]"); return [('controle: cor chegou', v[0], '#ff0000'), ('padding', v[1], [30] * 4), ('token', v[2], n)]
@caso('K07', 'B07: sem fazer nada na copia, o valor do gap segue o token')
def k07(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',20); await q.apply(c.mainInstance(),'sp',['rowGap','columnGap']);"); e.token_valor('base-' + I, 'spacing', I.lower() + '.sp', '34')
    v = le(e, I, f"return [q.gaps({J(r['main'])}),q.gaps({J(r['copy'])})]"); return [('principal', v[0], [34, 34]), ('copia', v[1], [34, 34])]
@caso('K07b', 'B07: token de gap reaplicado na copia continua la depois de o principal mudar')
def k07b(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',20); await q.apply(c.mainInstance(),'sp',['rowGap','columnGap']); "); n = I.lower() + '.sp'; e.sel(r['copy']); e.token_menu('base-' + I, 'spacing', n, 'All'); L = f"return q.tk({J(r['copy'])},'columnGap')??null"; a = le(e, I, L); cor(e, r['main'], 'ff0000')
    return [('controle: aplicou na copia', a, n), ('continua', le(e, I, L), n)]
@caso('K08', 'B08: o valor de maiusculas segue o token na copia')
def k08(e, I):
    r = botao(e, I, "await q.tok('textCase','tc','uppercase');"); n = I.lower() + '.tc'; e.sel(r['ml']); e.token_clica('base-' + I, 'text-case', n); e.token_valor('base-' + I, 'text-case', n, 'lowercase')
    return [('principal e copia', le(e, I, f"return [{J(r['ml'])},{J(r['cl'])}].map(i=>q.s(i).textTransform)"), ['lowercase'] * 2)]
@caso('K11', 'contorno B11: valor temporario diferente antes do final')
def k11(e, I):
    r = botao(e, I, "await q.tok('borderRadius','r',4); await q.tok('borderWidth','w',4); const m=c.mainInstance(); m.strokes=[{strokeColor:'#000000',strokeOpacity:1,strokeStyle:'solid',strokeWidth:1,strokeAlignment:'inner'}]; await q.apply(m,'r',q.R4); await q.apply(m,'w',['strokeWidth']);"); n = I.lower()
    for sec, k, val in (('border-radius', '.r', '8'), ('stroke-width', '.w', '5'), ('border-radius', '.r', '7'), ('stroke-width', '.w', '8'), ('border-radius', '.r', '8')): e.token_valor('base-' + I, sec, n + k, val)
    return [('raio e contorno', le(e, I, f"const m=q.s({J(r['main'])}); return [m.borderRadiusTopLeft,q.stroke(m)[1]]"), [8, 8])]
@caso('K23', 'contorno B23: subir o padding em passos')
def k23(e, I):
    r = e.js("const p=await q.newPage(); const b=q.board({name:'Btn',flex:{gap:4,pad:[6,12,6,12]}}); q.rect({parent:b,name:'Icone',w:20,h:20}); q.rect({parent:b,name:'Rotulo',w:30,h:17}); await q.settle(); return {b:b.id}", I)
    e.sel(r['b']); [escreve(e, 'Vertical padding', x) for x in (12, 20)]; return [('altura', le(e, I, f"return Math.round(q.s({J(r['b'])}).height*10)/10"), 60)]

@caso('K15', 'contorno B08: com a outra pagina aberta, desligar e ligar o conjunto refaz o layout')
def k15(e, I, so_abrir=False):
    r = e.js("const a=await q.newPage('aberta'); const b=await q.newPage('fechada'); await q.tok('spacing','sp',10); const t=q.board({name:'Tela',flex:{}}); const x=q.rect({parent:t}); await q.apply(t,'sp',['paddingTop','paddingRight','paddingBottom','paddingLeft']); await q.settle(); await q.open(a.id); return {t:t.id,x:x.id,b:b.id}", I)
    e.token_valor('base-' + I, 'spacing', I.lower() + '.sp', '40'); e.g.wait_for_timeout(3000); e.g.get_by_test_id('page-' + r['b']).click(); e.g.wait_for_timeout(2500); L = f"const t=q.s({J(r['t'])}),x=q.s({J(r['x'])}); return [t.width,x.x-t.x]"; a = e.js(L, I)
    if so_abrir: return [('so abrir a pagina', a, [100, 40])]
    e.js("q.set().toggleActive(); await q.wt(1500); q.set().toggleActive(); await q.settle(1500)", I); return [('controle: antes', a, [40, 10]), ('depois de desligar e ligar', e.js(L, I), [100, 40])]
@caso('K15b', 'B08: abrir a pagina ja refaz o layout?')
def k15b(e, I): return k15(e, I, True)
@caso('K15c', 'contorno B08: editar o token com a pagina afetada aberta')
def k15c(e, I):
    r = e.js("const b=await q.newPage(); await q.tok('spacing','sp',10); const t=q.board({name:'Tela',flex:{}}); const x=q.rect({parent:t}); await q.apply(t,'sp',['paddingTop','paddingRight','paddingBottom','paddingLeft']); await q.settle(); return {t:t.id,x:x.id}", I)
    e.token_valor('base-' + I, 'spacing', I.lower() + '.sp', '40'); return [('depois', le(e, I, f"const t=q.s({J(r['t'])}),x=q.s({J(r['x'])}); return [t.width,x.x-t.x]"), [100, 40])]

@caso('U30', 'API: applyToken chamado duas vezes mantem o token')
def u30(e, I):
    v = e.js("const p=await q.newPage(); await q.tok('borderRadius','r',8); const b=q.board({}); const t=q.t('r'); b.applyToken(t,['borderRadiusTopLeft']); await q.settle(); const a=q.tk(b,'borderRadiusTopLeft')??null; b.applyToken(t,['borderRadiusTopLeft']); await q.settle(); return [a,q.tk(b,'borderRadiusTopLeft')??null]", I); n = I.lower() + '.r'
    return [('controle: primeira chamada', v[0], n), ('segunda chamada', v[1], n)]

@caso('U31', 'token de gap aplicado na copia fica depois de mudar a cor do principal, e redefinir tira o token')
def u31(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',30);"); n = I.lower() + '.sp'; e.sel(r['copy']); e.token_menu('base-' + I, 'spacing', n, 'All')
    L = f"const x=q.s({J(r['copy'])}); return [q.gaps(x),q.tk(x,'columnGap')??null,q.fill(x)]"; g0 = e.js(f"return q.gaps({J(r['main'])})", I); a = le(e, I, L); cor(e, r['main'], 'ff0000'); v = le(e, I, L)
    e.sel(r['copy']); e.g.get_by_test_id('layer-row').get_by_text('Btn', exact=True).first.click(button='right'); e.g.wait_for_timeout(400); e.g.get_by_text('Reset overrides', exact=True).first.click(); e.g.wait_for_timeout(1500); z = le(e, I, L)
    return [('controle: aplicado na copia', a[:2], [[30, 30], n]), ('controle: cor chegou', v[2], '#ff0000'), ('gap e token mantidos', v[:2], [[30, 30], n]), ('redefinir volta ao principal', z[:2], [g0, None])]
@caso('U32', 'token de maiusculas aplicado no texto da copia fica depois de mudar o texto do principal')
def u32(e, I):
    r = botao(e, I, "await q.tok('textCase','tc','uppercase');"); n = I.lower() + '.tc'; e.sel(r['cl']); e.token_clica('base-' + I, 'text-case', n)
    L = f"const x=q.s({J(r['cl'])}); return [x.textTransform,q.tk(x,'textCase')??null,q.fill({J(r['copy'])})]"; a = le(e, I, L); cor(e, r['ml'], '00aa00'); cor(e, r['main'], 'ff0000'); v = le(e, I, L)
    return [('controle: aplicado na copia', a[:2], ['uppercase', n]), ('controle: cor chegou', v[2], '#ff0000'), ('maiusculas e token mantidos', v[:2], ['uppercase', n])]
@caso('U33', 'mudar o gap de um eixo solta so o token desse eixo')
def u33(e, I):
    r = botao(e, I, "await q.tok('spacing','sp',20);"); n = I.lower() + '.sp'; e.sel(r['main']); e.token_menu('base-' + I, 'spacing', n, 'All'); e.js(f"q.s({J(r['main'])}).flex.columnGap=33", I)
    v = le(e, I, f"const m=q.s({J(r['main'])}); return [q.gaps(m),q.tk(m,'rowGap')??null,q.tk(m,'columnGap')??null]"); return [('controle: valores', v[0], [20, 33]), ('eixo mudado sem token', v[2], None), ('outro eixo com token', v[1], n)]

def recarrega(e, I, *casos):
    """Token posto na copia pela interface; recarrega (vale o que o servidor salvou), muda o principal, le, recarrega e le de novo.
    Varios casos dividem as mesmas duas recargas: cada um tem pagina, peca e token proprios. Devolve um resultado por caso."""
    X = []; volta = lambda: (e.js("await penpot.waitForSave(20000)", I), e.abre()); vai = lambda x: e.js(f"await q.open({J(x['p'])})", x['i'])
    for k, (prep, menu, sec, alvo, L, quer) in enumerate(casos):
        i = I + ('' if len(casos) == 1 else 'abc'[k]); r = botao(e, i, prep); n = i.lower() + '.t'; e.sel(r[alvo]); menu(e, i, n)
        x = dict(r, i=i, n=n, q=quer(n), L=L % J(r[alvo])); x['a'] = le(e, i, x['L']); X.append(x)
    volta()
    for x in X:
        vai(x); e.js(f"q.s({J(x['main'])}).fills=[{{fillColor:'#ff0000',fillOpacity:1}}]; q.s({J(x['ml'])}).fills=[{{fillColor:'#00aa00',fillOpacity:1}}]; await q.settle(1500)", x['i'])
        x['f'] = e.js(f"return q.fill({J(x['copy'])})", x['i']); x['b'] = le(e, x['i'], x['L'])
    volta()
    for x in X: vai(x); x['c'] = le(e, x['i'], x['L'])
    return [[('controle: aplicado', x['a'], x['q']), ('controle: cor chegou', x['f'], '#ff0000'), ('mantido depois de recarregar e mudar o principal', x['b'], x['q']), ('mantido depois de recarregar de novo', x['c'], x['q'])] for x in X]
def menu_pads(e, I, n): e._token('base-' + I, 'spacing', n).click(button='right'); e.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('All', exact=True).nth(1).click(); e.g.wait_for_timeout(600); e.camadas()
REC = {'U34': ("await q.tok('spacing','t',30);", menu_pads, 'spacing', 'copy', "const x=q.s(%s); return [q.pads(x),q.tk(x,'paddingTop')??null]", lambda n: [[30] * 4, n]),
       'U35': ("await q.tok('spacing','t',30);", lambda e, I, n: e.token_menu('base-' + I, 'spacing', n, 'All'), 'spacing', 'copy', "const x=q.s(%s); return [q.gaps(x),q.tk(x,'columnGap')??null]", lambda n: [[30, 30], n]),
       'U36': ("await q.tok('textCase','t','uppercase');", lambda e, I, n: e.token_clica('base-' + I, 'text-case', n), 'text-case', 'cl', "const x=q.s(%s); return [x.textTransform,q.tk(x,'textCase')??null]", lambda n: ['uppercase', n])}
FEITO = {}
def rec(e, I, k):
    """Pedidos juntos, os tres rodam de uma vez no primeiro; sozinho, roda so o pedido."""
    if k not in FEITO:
        ks = [x for x in REC if x in PEDIDOS and x not in FEITO] or [k]; FEITO.update(zip(ks, recarrega(e, I, *[REC[x] for x in ks])))
    return FEITO.pop(k)
@caso('U34', 'token de padding na copia sobrevive a recarregar')
def u34(e, I): return rec(e, I, 'U34')
@caso('U35', 'token de gap na copia sobrevive a recarregar')
def u35(e, I): return rec(e, I, 'U35')
@caso('U36', 'token de maiusculas no texto da copia sobrevive a recarregar')
def u36(e, I): return rec(e, I, 'U36')

@caso('U37', 'texto medido por outra aba durante um movimento nao salvo fica com o tamanho certo')
def u37(e, I):
    """A aba A mede, mas a gravacao da medida (espera de 50 ms do rxjs, via setInterval) e o envio de um movimento ficam presos; a aba B mede e salva.
    A medida de B chega em A por baixo do movimento. Depois A grava a sua."""
    g = e.g; g.evaluate("""() => { window.__seg = true; window.__fila = []; window.__esp = []; const si = window.setInterval, ci = window.clearInterval, f = window.fetch; let n = 0;
        window.setInterval = (h, t, ...a) => { if (!(window.__seg && t === 50)) return si(h, t, ...a); const k = 'preso' + n++; window.__esp.push({k, go: () => si(h, t, ...a)}); return k };
        window.clearInterval = k => { const x = window.__esp.find(x => x.k === k); if (!x) return ci(k); x.fim = true; if (x.id) ci(x.id) };
        window.__solta = () => { window.__seg = false; window.__esp.forEach(x => { if (!x.fim) x.id = x.go() }) };
        window.fetch = (u, o) => /update-file/.test(String(u && u.url || u)) && window.__preso ? new Promise(r => window.__fila.push(r)).then(() => f(u, o)) : f(u, o) }""")
    pg = e.js("return penpot.currentPage.id", I); c = e.b.new_context(storage_state=Q + '/../agente/estado.json', viewport={'width': 1600, 'height': 1000}); h = c.new_page()
    srv = lambda i: next(p['objects'][i] for p in e.get('get-file?id=' + e.fid)['data']['pagesIndex'].values() if i in p['objects'])
    def espera(f, n=40):
        for _ in range(n):
            if f(): return True
            g.wait_for_timeout(400); h.wait_for_timeout(100)
        return False
    try:
        h.goto(f'{e.B}/#/workspace?team-id={T}&file-id={e.fid}&page-id={pg}', timeout=60000); h.get_by_role('tab', name='Layers').wait_for(timeout=60000); h.wait_for_timeout(3000)
        i = e.js("const t=penpot.createText('Texto medido pela outra aba'); t.growType='auto-width'; t.x=q.nx; t.y=0; await penpot.waitForSave(20000); return t.id", I); a = srv(i)['selrect']['width']
        g.evaluate("window.__preso = true"); e.js(f"const t=q.s({J(i)}); t.x+=50", I)
        mediu = espera(lambda: srv(i)['selrect']['width'] > 5); g.wait_for_timeout(1500)
        presos = g.evaluate("window.__esp.filter(x => !x.fim).length"); g.evaluate("window.__preso = false; window.__fila.splice(0).forEach(r => r()); window.__solta()")
        g.wait_for_timeout(6000); f = srv(i); sr = f['selrect']
        return [('controle: criado sem medida', a <= 1, True), ('controle: a outra aba mediu', mediu, True), ('controle: gravacao da medida presa', presos > 0, True), ('caixa desenhada = largura do texto', [sr['width'] > 5, abs(sr['width'] - f['width']) < .5], [True, True])]
    finally: c.close()

@caso('U38', 'renomear um token leva junto o mesmo nome do outro conjunto (tema escuro)')
def u38(e, I):
    r = botao(e, I, "await q.tok('color','ink','#00aa00'); const z=q.set('escuro'); await q.tok('color','ink','#112233',z); await q.apply(c.mainInstance(),'ink',['fill']);")
    n = I.lower() + '.ink'; L = f"const s=k=>q.set(k).tokens.map(t=>t.name).join(); return [q.fill({J(r['copy'])}),q.tk({J(r['copy'])},'fill')??null,s('base'),s('escuro')]"; a = le(e, I, L)
    e._token('base-' + I, 'color', n).click(button='right'); e.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('Edit token').click()
    M = e.g.get_by_test_id('token-update-create-modal'); M.wait_for(); M.get_by_label('Name').first.fill(I.lower() + '.tinta'); e.g.wait_for_timeout(500); M.get_by_role('button', name='Save').click()
    R = e.g.get_by_test_id('token-remapping-modal'); R.wait_for(); e.foto('u38'); R.get_by_role('button', name='Remap tokens').click(); e.g.wait_for_timeout(1500); e.camadas(); v = le(e, I, L); m = I.lower() + '.tinta'
    return [('controle: antes', a, ['#112233', n, n, n]), ('controle: renomeado no conjunto', v[2], m), ('uso segue o nome novo', v[1], m), ('outro conjunto segue', v[3], m), ('cor do tema mantida', v[0], '#112233')]
@caso('U39', 'trocar a variante dentro do principal mantem o texto posto na copia')
def u39(e, I):
    r = e.js("""const p=await q.newPage(); const f=()=>q.button({label:'Ok'}); const v=await q.variants('Btn',['State'],[[['Default'],f()],[['Hover'],f()]]); await q.settle();
const b=q.board({name:'Card',flex:{gap:4,pad:[8,8,8,8]}}); q.inst(q.s(v.main.Default).component(),b); const c=q.comp('Card',b); await q.settle(); const i=q.inst(c); await q.settle();
q.path(i.id,'Btn','Label').characters='Salvar'; await q.settle(); return {mb:q.path(c.mainInstance().id,'Btn').id,copy:i.id}""", I)
    L = f"const b=q.path({J(r['copy'])},'Btn'); return [b.component().variantProps.State,q.path(b.id,'Label').characters]"; a = le(e, I, L); troca_variante(e, r['mb'], 'Default', 'Hover'); v = le(e, I, L)
    return [('controle: antes', a, ['Default', 'Salvar']), ('copia segue a troca do principal', v[0], 'Hover'), ('texto da copia mantido', v[1], 'Salvar')]

@caso('U40', 'clicar no desenho seleciona a peca; Ctrl+clique, a de dentro')
def u40(e, I):
    e.js("""const p=await q.newPage(); const t=q.board({name:'Tela',w:500,h:400,fill:'#ffffff',x:0,y:0}); const k=q.board({name:'Card',w:200,h:100,fill:'#00aa00',parent:t}); k.x=100; k.y=100; const i=q.rect({name:'Icone',parent:k,w:40,h:40,fill:'#ff0000'}); i.x=120; i.y=120; penpot.viewport.zoomIntoView([t]); await q.settle(); return 1""", I)
    g = e.g; e.camadas(); g.wait_for_timeout(500); R = []; S = lambda: e.js("return penpot.selection.map(s=>s.name).join()", I)
    for x, y, m in [(250, 180, None), (140, 140, 'Control')]:
        a, b = ponto(e, x, y); g.mouse.move(a - 30, b - 30); g.mouse.move(a, b, steps=5); g.wait_for_timeout(500)
        if m: g.keyboard.down(m); g.wait_for_timeout(400)
        g.mouse.click(a, b); g.wait_for_timeout(400)
        if m: g.keyboard.up(m)
        R.append(S()); g.keyboard.press('Escape'); g.wait_for_timeout(300)
    return [('clique', R[0], 'Card'), ('Ctrl+clique', R[1], 'Icone')]

# ---- funcoes novas do fork (V..): usar, propagar, desfazer, recarregar, validar
VALE = "const er=penpot.currentFile.validate(); if(er.length) return 'invalido: '+er.map(x=>x.code).join();"
def desfaz(e): e.camadas(); e.g.keyboard.press('Control+z'); e.g.wait_for_timeout(1200)
def volta(e, I, pag): e.js("await penpot.waitForSave(20000)", I); e.abre(); e.js(f"await q.open({J(pag)})", I)
def ponto(e, x, y):  # ponto da pagina -> ponto da tela
    b = e.js("const v=penpot.viewport; return [v.center.x,v.center.y,v.zoom]"); c = e.g.locator('.viewport-controls').first.bounding_box()
    return c['x'] + c['width'] / 2 + (x - b[0]) * b[2], c['y'] + c['height'] / 2 + (y - b[1]) * b[2]
@caso('V01', 'F03: redefinir so uma alteracao da copia')
def v01(e, I):
    r = botao(e, I); e.js(f"q.s({J(r['cl'])}).fills=[{{fillColor:'#ff0000',fillOpacity:1}}]; q.s({J(r['copy'])}).fills=[{{fillColor:'#0000ff',fillOpacity:1}}]; await q.settle()", I)
    L = f"{VALE} return [q.fill({J(r['cl'])}),q.fill({J(r['copy'])})]"; a = le(e, I, L); e.sel(r['copy']); e.lado.get_by_text('Overrides (2)').click(); e.foto('v01'); e.lado.get_by_role('button', name='Reset Fill in Label').click(); e.g.wait_for_timeout(800)
    b = le(e, I, L); n = e.lado.get_by_text('Overrides (1)').count(); desfaz(e); z = le(e, I, L); e.sel(r['copy'])
    if not e.lado.get_by_role('button', name='Reset Fill in Label').count(): e.lado.get_by_text('Overrides (2)').click()
    e.lado.get_by_role('button', name='Reset Fill in Label').click(); e.g.wait_for_timeout(500); cor(e, r['ml'], '00aa00'); cor(e, r['main'], '123456'); s = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    return [('controle: alterada', a, ['#ff0000', '#0000ff']), ('so o texto volta', b, ['#ffffff', '#0000ff']), ('lista encolhe', n, 1), ('desfazer', z, ['#ff0000', '#0000ff']), ('volta a herdar so ele', s, ['#00aa00', '#0000ff']), ('depois de recarregar', f, ['#00aa00', '#0000ff'])]
@caso('V02', 'F05: propriedade que mostra ou esconde uma camada')
def v02(e, I):
    r = botao(e, I); e.sel(r['ml']); e.lado.get_by_role('button', name='Create property to show the layer').click(); e.g.wait_for_timeout(600); e.sel(r['copy']); e.foto('v02')
    L = f"{VALE} return [q.s({J(r['cl'])}).hidden,q.s({J(r['ml'])}).hidden,q.fill({J(r['cl'])})]"; k = e.lado.get_by_role('switch', name='Show Label'); a = k.get_attribute('aria-checked'); k.click(); e.g.wait_for_timeout(600); b = le(e, I, L)
    cor(e, r['ml'], '00aa00'); c = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L); e.sel(r['copy']); e.lado.get_by_role('switch', name='Show Label').click(); e.g.wait_for_timeout(500); g = le(e, I, L); desfaz(e); z = le(e, I, L)
    return [('ligada no comeco', a, 'true'), ('esconde so na copia', b, [True, False, '#ffffff']), ('segue herdando a cor', c, [True, False, '#00aa00']), ('depois de recarregar', f, [True, False, '#00aa00']), ('mostra de novo', g[0], False), ('desfazer', z[0], True)]
@caso('V03', 'F12: propriedade que edita um texto')
def v03(e, I):
    r = botao(e, I); e.sel(r['ml']); e.lado.get_by_role('button', name='Create property to edit the text').click(); e.g.wait_for_timeout(600); e.sel(r['copy']); e.foto('v03')
    L = f"{VALE} const w=q.s({J(r['copy'])}).width; return [q.s({J(r['cl'])}).characters,q.s({J(r['ml'])}).characters,q.fill({J(r['cl'])}),w>q.s({J(r['main'])}).width+20]"
    c = e.lado.get_by_role('textbox', name='Label', exact=True); c.fill('Salvar tudo agora'); c.press('Enter'); e.g.wait_for_timeout(800); b = le(e, I, L); cor(e, r['ml'], '00aa00'); d = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    e.sel(r['copy']); c = e.lado.get_by_role('textbox', name='Label', exact=True); c.fill('Outro'); c.press('Enter'); e.g.wait_for_timeout(600); g = le(e, I, L); desfaz(e); z = le(e, I, L)
    t = 'Salvar tudo agora'; return [('muda so na copia e o botao cresce', b, [t, 'Ok', '#ffffff', True]), ('segue herdando a cor', d, [t, 'Ok', '#00aa00', True]), ('depois de recarregar', f, [t, 'Ok', '#00aa00', True]), ('edita de novo', g[0], 'Outro'), ('desfazer', z[0], t)]
@caso('V04', 'F01: propriedades da peca interna no painel da copia de fora')
def v04(e, I):
    r = e.js("""const p=await q.newPage(); const c=q.comp('Btn',q.button({label:'Ok'})); const b=q.board({name:'Card',flex:{gap:4,pad:[8,8,8,8]}}); q.inst(c,b); const k=q.comp('Card',b); await q.settle(); const i=q.inst(k); await q.settle();
return {p:p.id,ml:q.path(c.mainInstance().id,'Label').id,mb:q.path(k.mainInstance().id,'Btn').id,copy:i.id,cl:q.path(i.id,'Btn','Label').id,mcl:q.path(k.mainInstance().id,'Btn','Label').id}""", I)
    e.sel(r['ml']); e.lado.get_by_role('button', name='Create property to show the layer').click(); e.g.wait_for_timeout(500); e.sel(r['mb']); e.lado.get_by_role('button', name='Expose the properties of this copy').click(); e.g.wait_for_timeout(500)
    e.sel(r['copy']); e.foto('v04'); L = f"{VALE} return [q.s({J(r['cl'])}).hidden,q.s({J(r['mcl'])}).hidden,q.s({J(r['ml'])}).hidden]"; e.lado.get_by_role('group', name='Btn').get_by_role('switch', name='Show Label').click(); e.g.wait_for_timeout(600); b = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    return [('esconde so na copia de fora', b, [True, False, False]), ('depois de recarregar', f, [True, False, False])]
@caso('V05', 'F07: pecas preferidas aparecem primeiro na troca')
def v05(e, I):
    r = e.js("""const p=await q.newPage(); const f=n=>{const b=q.board({name:n,w:20,h:20,fill:'#00aa00'}); return q.comp(n,b)}; const n=['A','B','C'].map(x=>'Ic'+x+q.ID); const [a,b,c]=n.map(f); const k=q.board({name:'Card',flex:{gap:4,pad:[8,8,8,8]}}); q.inst(a,k); const K=q.comp('Card',k); await q.settle(); const i=q.inst(K); await q.settle();
return {p:p.id,n,ms:K.mainInstance().children[0].id,copy:i.id,cs:i.children[0].id}""", I); C3 = r['n'][2]
    e.sel(r['ms']); e.lado.get_by_test_id('component-pill-button').click(); e.g.wait_for_timeout(1000); e.lado.get_by_role('button', name=f'Add {C3} to the preferred components').click(); e.g.wait_for_timeout(800); e.js("await penpot.waitForSave(20000)", I); volta(e, I, r['p'])
    e.sel(r['cs']); e.lado.get_by_test_id('component-pill-button').click(); e.g.wait_for_timeout(1000); e.foto('v05'); S = e.lado.get_by_role('region', name='Preferred'); n = [S.count(), S.get_by_title(C3, exact=True).count(), S.get_by_title(r['n'][1], exact=True).count()]; S.get_by_title(C3, exact=True).first.click(); e.g.wait_for_timeout(1500)
    v = le(e, I, f"{VALE} return [q.s({J(r['copy'])}).children[0].component().name,q.s({J(r['ms'])}).component().name]")
    return [('so a preferida na secao', n, [1, 1, 0]), ('troca so na copia', v, [C3, r['n'][0]])]
@caso('V06', 'Comentario preso a uma camada')
def v06(e, I):
    r = e.js("""const p=await q.newPage(); const t=q.board({name:'Tela',w:500,h:400,fill:'#ffffff',x:0,y:0}); const k=q.board({name:'Card',w:200,h:100,fill:'#00aa00',parent:t}); k.x=100; k.y=100; const i=q.rect({name:'Icone',parent:k,w:40,h:40,fill:'#ff0000'}); i.x=120; i.y=120; penpot.viewport.zoomIntoView([t]); await q.settle(); return {p:p.id,t:t.id,k:k.id,i:i.id}""", I)
    g = e.g; g.wait_for_timeout(500); x, y = ponto(e, 140, 140); e.camadas(); g.get_by_role('button', name=re.compile('^Comments')).first.click(); g.wait_for_timeout(500); g.mouse.move(x - 5, y); g.mouse.move(x, y, steps=4); g.wait_for_timeout(500); g.mouse.click(x, y); g.wait_for_timeout(600)
    M = g.get_by_test_id('comment-layer'); a = M.inner_text().strip(); M.get_by_role('button', name='Mark the layer inside').click(); b = M.inner_text().strip(); M.get_by_role('button', name='Mark the parent layer').click(); c = M.inner_text().strip(); e.foto('v06')
    g.keyboard.press('Tab'); g.locator('[contenteditable=true]').last.click(); g.keyboard.type('Ver isto'); g.get_by_role('button', name='Post', exact=True).last.click(); g.wait_for_timeout(1500)
    th = lambda: next(({'pos': [round(t['position']['x']), round(t['position']['y'])], 'cam': t.get('shapeId') == r['k']} for t in e.get('get-comment-threads?file-id=' + e.fid)), None); s = th()
    pino = lambda: (lambda b: [round(b['x']), round(b['y'])])(g.locator('[data-testid^="floating-thread-bubble-"]').first.bounding_box()); g.keyboard.press('Escape'); g.wait_for_timeout(400); p0 = pino()
    e.js(f"const k=q.s({J(r['k'])}); k.x+=100; await q.settle()", I); g.wait_for_timeout(1200); p1 = pino(); z = e.js("return penpot.viewport.zoom"); s1 = th(); e.js(f"q.s({J(r['k'])}).remove(); await q.settle()", I); g.wait_for_timeout(1000); p2 = pino()
    return [('clique marca o Card', a, 'Card'), ('descer marca o Icone', b, 'Icone'), ('subir volta ao Card', c, 'Card'), ('salvo preso ao Card', s, {'pos': [140, 140], 'cam': True}), ('pino acompanha na tela', abs(p1[0] - p0[0] - 100 * z) < 3 and abs(p1[1] - p0[1]) < 3, True), ('camada apagada: pino fica', p2, p1)]

@caso('V07', 'F04: editar a mesma camada em todas as variantes')
def v07(e, I):
    r = par(e, I); e.js(f"q.s({J(r['a'])}).name", I); la, lb = [e.js(f"return q.path({J(r[k])},'Label').id", I) for k in 'ab']; e.sel(la); e.lado.get_by_role('button', name='Select in all variants').click(); e.g.wait_for_timeout(600); e.foto('v07')
    n = e.js("return penpot.selection.map(s=>s.id).sort()", I); escreve(e, 'Color', 'ff0000'); L = f"{VALE} return [q.fill({J(la)}),q.fill({J(lb)}),q.fill({J(r['cl'])})]"; v = le(e, I, L); desfaz(e); z = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    return [('seleciona as duas', n, sorted([la, lb])), ('muda as duas e a copia', v, ['#ff0000'] * 3), ('um desfazer volta as duas', z, ['#ffffff'] * 3), ('depois de recarregar', f, ['#ffffff'] * 3)]
def imagem(p):  # tela da pagina em pixels
    import io; from PIL import Image; return Image.open(io.BytesIO(p.screenshot())).convert('RGB')
def opcao(e, rotulo, atual, nova):  # troca um select do painel de prototipo
    e.lado.get_by_role('combobox').filter(has_text=atual).first.click(); e.g.wait_for_timeout(300); e.g.get_by_role('option', name=nova, exact=True).first.click(); e.g.wait_for_timeout(500)
@caso('V08', 'F11: copia troca de variante no visualizador')
def v08(e, I):
    r = e.js("""const p=await q.newPage(); const f=(l,c)=>q.button({label:l,fill:c}); const v=await q.variants('Btn',['State'],[[['Default'],f('Parado','#3366ff')],[['Hover'],f('Passou','#ff0000')]]); await q.settle();
const t=q.board({name:'Tela',w:400,h:300,fill:'#ffffff',flex:{dir:'column',gap:20,pad:[40,40,40,40]}}); const c=q.s(v.main.Default).component(); const i=q.inst(c,t), j=q.inst(c,t); await q.settle(); return {p:p.id,t:t.id,a:v.main.Default,i:i.id,j:j.id}""", I)
    g = e.g; e.sel(r['a']); e.lado.get_by_role('tab', name='Prototype').click(); g.wait_for_timeout(400); e.lado.get_by_role('button', name='Add interaction').click(); g.wait_for_timeout(500); e.lado.get_by_role('button', name='Options').first.click(); g.wait_for_timeout(300); opcao(e, 'Action', 'Navigate to', 'Change to variant'); e.foto('v08'); e.lado.locator('input[role=combobox]').last.click(); g.wait_for_timeout(300); g.get_by_role('option', name='Hover', exact=True).first.click(); g.wait_for_timeout(500); e.foto('v08b')
    e.js("await penpot.waitForSave(20000)", I); h = e.ctx.new_page()
    try:
        h.goto(f"{e.B}/#/view?file-id={e.fid}&page-id={r['p']}&section=interactions&index=0&frame-id={r['t']}", timeout=60000); h.wait_for_timeout(6000); h.screenshot(path=f'{Q}/e2e/v08c.png')
        azul, verm, branco = (0x33, 0x66, 0xff), (0xff, 0, 0), (255, 255, 255); im = imagem(h); W, H = im.size
        xs = [x for x in range(0, W, 2) if any(im.getpixel((x, y)) == azul for y in range(60, H, 6))]; ys = [y for y in range(60, H) if im.getpixel((xs[2], y)) == azul]; x = xs[2]; y1, y2 = ys[0] + 6, ys[-1] - 6
        T = lambda: [{azul: 'azul', verm: 'vermelho'}.get(imagem(h).getpixel((x, y)), 'outra') for y in (y1, y2)]; a = T()
        h.mouse.click(x, y1); h.wait_for_timeout(1500); c = T(); h.screenshot(path=f'{Q}/e2e/v08d.png'); h.reload(); h.wait_for_timeout(5000); z = T()
    finally: h.close()
    v = le(e, I, f"{VALE} return [q.s({J(r['i'])}).component().variantProps.State,q.s({J(r['j'])}).component().variantProps.State]")
    return [('comeca parado', a, ['azul', 'azul']), ('so a clicada troca', c, ['vermelho', 'azul']), ('recarregar volta', z, ['azul', 'azul']), ('arquivo nao muda', v, ['Default', 'Default'])]
@caso('V09', 'F06: quadro com tema proprio')
def v09(e, I):
    r = e.js("""const p=await q.newPage(); const a=q.set('claro'), b=q.set('escuro'); await q.tok('color','fundo','#ffffff',a); await q.tok('color','texto','#111111',a); await q.tok('color','fundo','#222222',b); await q.tok('color','texto','#eeeeee',b);
const t1=q.L.tokens.addTheme({group:'modo'+q.ID,name:'Claro'}); await q.wt(300); const t2=q.L.tokens.addTheme({group:'modo'+q.ID,name:'Escuro'}); await q.wt(300); const T=n=>q.L.tokens.themes.find(t=>t.name===n&&t.group==='modo'+q.ID); T('Claro').addSet(a); await q.wt(200); T('Escuro').addSet(b); await q.wt(200); if(!T('Claro').active) T('Claro').toggleActive(); await q.settle(1500);
const k=q.button({label:'Ola'}); await q.apply(k,'fundo',['fill']); await q.apply(q.path(k,'Label'),'texto',['fill']); const c=q.comp('Card',k); await q.settle();
const t=q.board({name:'Tela',w:300,h:200,flex:{dir:'column',gap:10,pad:[10,10,10,10]}}); await q.apply(t,'fundo',['fill']); const i=q.inst(c,t); const s=q.inst(c); await q.settle(1500); return {p:p.id,m:c.mainInstance().id,ml:q.path(c.mainInstance().id,'Label').id,t:t.id,i:i.id,il:q.path(i.id,'Label').id,s:s.id}""", I)
    L = f"{VALE} return [q.fill({J(r['t'])}),q.fill({J(r['i'])}),q.fill({J(r['il'])}),q.fill({J(r['m'])}),q.fill({J(r['s'])}),q.s({J(r['i'])}).opacity??1]"
    claro = ['#ffffff', '#ffffff', '#111111', '#ffffff', '#ffffff', 1]; escuro = ['#222222', '#222222', '#eeeeee', '#ffffff', '#ffffff', 1]; meio = escuro[:5] + [.5]
    def tema(de, para): e.sel(r['t']); e.lado.get_by_role('region', name='Theme').get_by_role('combobox').first.click(); e.g.wait_for_timeout(300); e.g.get_by_role('option', name=para).first.click(); e.g.wait_for_timeout(1500)
    a = le(e, I, L); tema('Same', 'Escuro'); e.foto('v09'); b = le(e, I, L); desfaz(e); z = le(e, I, L); e.g.keyboard.press('Control+Shift+z'); e.g.wait_for_timeout(1200); y = le(e, I, L)
    e.js(f"q.s({J(r['m'])}).opacity=.5; await q.settle(2000)", I); c = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    n = e.js(f"const i=q.inst(q.s({J(r['m'])}).component(),q.s({J(r['t'])})); await q.settle(2000); const x=q.fill(i.id); i.remove(); return x", I); tema('Escuro', 'Same'); g = le(e, I, L)
    e.js("for(const t of q.L.tokens.themes) if(t.group==='modo'+q.ID&&t.active) t.toggleActive(); await q.settle()", I)
    return [('controle: tudo claro', a, claro), ('so o quadro escurece', b, escuro), ('um desfazer', z, claro), ('refazer', y, escuro), ('principal muda e a copia segue escura', c, meio), ('depois de recarregar', f, meio), ('copia nova no quadro', n, '#222222'), ('volta ao tema do arquivo', g, claro[:5] + [.5])]
@caso('V10', 'F14: reticencias e limite de linhas')
def v10(e, I):
    r = e.js("""const p=await q.newPage(); const b=q.board({name:'Card',w:160,h:200,flex:{dir:'column',pad:[10,10,10,10],h:'fix'}}); const t=q.text('uma frase bem comprida para ocupar varias linhas dentro de um cartao estreito e passar do limite',{parent:b,grow:'auto-height'}); q.item(t,{h:'fill'}); const c=q.comp('Card',b); await q.settle(1500); const i=q.inst(c), j=q.inst(c); await q.settle(1500); penpot.viewport.zoomIntoView([c.mainInstance(),i,j]); return {p:p.id,m:q.path(c.mainInstance().id,'Label').id,i:q.path(i.id,'Label').id,j:q.path(j.id,'Label').id}""", I)
    L = f"{VALE} return [{J(r['m'])},{J(r['i'])},{J(r['j'])}].map(x=>[q.s(x).maxLines??null,Math.round(q.s(x).height/q.s({J(r['m'])}).fontSize/1.2)])"
    def limite(x, n):
        e.sel(x); m = e.lado.get_by_label('Max lines', exact=True)
        if not m.count():
            if not e.lado.get_by_text('Truncate with ellipsis').count(): e.lado.get_by_test_id('text-align-options-button').click(); e.g.wait_for_timeout(400)
            if not m.count(): e.lado.get_by_text('Truncate with ellipsis').click(); e.g.wait_for_timeout(500)
        escreve(e, 'Max lines', n); e.g.wait_for_timeout(800)
    a = le(e, I, L); limite(r['m'], 2); e.foto('v10'); b = le(e, I, L); desfaz(e); z = le(e, I, L); limite(r['m'], 2); limite(r['i'], 3); limite(r['m'], 1); c = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L); e.sel(r['i']); e.foto('v10b')
    n = a[0][1]; return [('controle: varias linhas', n > 3, True), ('limite no principal chega nas copias', b, [[2, 2]] * 3), ('desfazer', z, a), ('copia com limite proprio', c, [[1, 1], [3, 3], [1, 1]]), ('depois de recarregar', f, [[1, 1], [3, 3], [1, 1]])]
@caso('V11', 'F10: copias herdam as interacoes')
def v11(e, I):
    r = botao(e, I, "const A=q.board({name:'A',w:200,h:200}), B=q.board({name:'B',w:200,h:200}); q.RA=[A.id,B.id];"); d = e.js("return ['A','B'].map(n=>penpot.currentPage.root.children.find(x=>x.name===n).id)", I); A, B = d
    dest = lambda x: f"(q.s({J(x)}).interactions||[]).map(i=>(i.action.relativeTo||i.action.destination).id)"; L = f"{VALE} return [{dest(r['main'])},{dest(r['copy'])},{dest(r['cl'])}]"
    def liga(x, t): e.js(f"const s=q.s({J(x)}); for(const i of [...(s.interactions||[])]) s.removeInteraction(i); s.addInteraction('click',{{type:'navigate-to',destination:q.s({J(t)})}}); await q.settle(1500)", I)
    liga(r['main'], A); a = le(e, I, L); desfaz(e); desfaz(e); z = le(e, I, L)  # criar interacao sao 2 passos no Penpot: ela e "mostrar destino no visualizador"
    liga(r['main'], A); liga(r['main'], B); b = le(e, I, L); e.js(f"q.s({J(r['ml'])}).addInteraction('click',{{type:'open-overlay',destination:q.s({J(A)}),relativeTo:q.s({J(r['main'])})}}); await q.settle(1500)", I); m = le(e, I, L); liga(r['copy'], A); liga(r['main'], A); liga(r['main'], B); c = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    e.sel(r['copy']); e.lado.get_by_role('tab', name='Design').click(); e.g.wait_for_timeout(400); e.lado.get_by_text(re.compile(r'^Overrides \(')).click(); e.foto('v11'); e.lado.get_by_role('button', name=re.compile('Reset Interactions')).first.click(); e.g.wait_for_timeout(1000); g = le(e, I, L)
    return [('interacao do principal chega na copia', a, [[A], [A], []]), ('desfazer', z, [[], [], []]), ('trocar destino', b, [[B], [B], []]), ('destino interno vira o da copia', m, [[B], [B], [r['copy']]]), ('copia sobrescreve', c, [[B], [A], [r['copy']]]), ('depois de recarregar', f, [[B], [A], [r['copy']]]), ('redefinir volta a herdar', g, [[B], [B], [r['copy']]])]
@caso('V13', 'F10: copia nova de principal com interacao criada e apagada')
def v13(e, I):
    r = botao(e, I, "const A=q.board({name:'A',w:200,h:200}); q.RA=[A.id];"); A = e.js("return penpot.currentPage.root.children.find(x=>x.name==='A').id", I)
    e.js(f"const s=q.s({J(r['main'])}); s.addInteraction('click',{{type:'navigate-to',destination:q.s({J(A)})}}); await q.settle(1200); s.removeInteraction(s.interactions[0]); await q.settle(1200)", I)
    n = lambda: e.js(f"const m=q.s({J(r['main'])}); return penpot.currentPage.findShapes({{}}).filter(x=>x.name===m.name).length", I); a = n()
    e.sel(r['copy']); e.g.keyboard.press('Control+d'); e.g.wait_for_timeout(1500); b = n()
    c = e.js(f"const i=q.inst(q.s({J(r['main'])}).component()); await q.settle(1500); return [!!i, i&&(i.interactions||[]).length, i&&i.isComponentCopyInstance()]", I); d = n(); v = e.js("return penpot.currentFile.validate().map(x=>x.code)", I); volta(e, I, r['p']); f = n()
    return [('duplicar pela interface', b, a + 1), ('instanciar', c, [True, 0, True]), ('na pagina', d, a + 2), ('depois de recarregar', f, a + 2), ('validate', v, [])]
@caso('V12', 'F02: slot livre')
def v12(e, I):
    r = e.js("""const p=await q.newPage(); const b=q.board({name:'Card',w:260,h:200,flex:{dir:'column',gap:8,pad:[12,12,12,12],h:'fix'}}); const t=q.text('Titulo',{parent:b,name:'Titulo'}); const s=q.board({name:'Area',w:200,h:120,parent:b,flex:{dir:'column',gap:6,pad:[4,4,4,4],h:'fix'}}); q.item(s,{w:'fill',h:'fill'}); q.text('padrao',{parent:s,name:'Padrao'}); const c=q.comp('Card',b); await q.settle(1200);
const k=q.comp('Botao',q.button({label:'Ok'})); const i=q.inst(c), o=q.inst(k), z=penpot.createRectangle(); z.name='Solto'; z.resize(40,40); await q.settle(1000); const m=c.mainInstance(); m.x=0;m.y=0; i.x=400;i.y=0; o.x=0;o.y=400; z.x=400;z.y=400; k.mainInstance().x=900; await q.settle(1000);
penpot.viewport.zoomIntoView([m,i,o,z]); await q.wt(500); return {p:p.id,m:m.id,ms:q.path(m.id,'Area').id,mt:q.path(m.id,'Titulo').id,i:i.id,s:q.path(i.id,'Area').id,o:o.id,z:z.id}""", I)
    L = f"{VALE} const s=q.s({J(r['s'])}); return [s.children.map(x=>[x.name,!!x.hidden]).sort(), s.children.filter(x=>x.name==='Slot content').flatMap(x=>x.children.map(y=>y.name)).sort(), q.fill(q.path({J(r['i'])},'Titulo').id)]"
    padrao = [['Padrao', False]]; cheio = [['Padrao', True], ['Slot content', False]]; preto = '#000000'
    def solta(x):
        a = e.js(f"const s=q.s({J(x)}), t=q.s({J(r['s'])}); return [s.x+s.width/2,s.y+s.height/2,t.x+t.width/2,t.y+t.height/2]", I); e.sel(x); m = e.g.mouse; m.move(*ponto(e, a[0], a[1])); m.down(); m.move(*ponto(e, a[0] + 20, a[1] - 20), steps=4); m.move(*ponto(e, a[2], a[3]), steps=12); e.g.wait_for_timeout(400); m.up(); e.g.wait_for_timeout(1500)
    e.sel(r['i']); solta(r['o']); fechado = le(e, I, L); 
    if e.js(f"return q.s({J(r['o'])}).parent.id!==penpot.currentPage.root.id", I): desfaz(e)
    e.js(f"const o=q.s({J(r['o'])}); o.x=0; o.y=400; await q.settle()", I)
    e.sel(r['ms']); e.lado.get_by_role('switch', name='Slot').click(); e.g.wait_for_timeout(1500); marcado = e.js(f"return q.s({J(r['s'])}).componentSlot", I)
    solta(r['o']); a = le(e, I, L); e.foto('v12'); desfaz(e); z = le(e, I, L); e.g.keyboard.press('Control+Shift+z'); e.g.wait_for_timeout(1200); y = le(e, I, L)
    solta(r['z']); b = le(e, I, L); geo = e.js(f"const s=q.s({J(r['s'])}), c=s.children.find(x=>x.name==='Slot content'), g=c.children.map(x=>[x.x,x.y,x.width,x.height]); return [c.width<=s.width&&c.height<=s.height&&c.x>=s.x&&c.y>=s.y, g.every(k=>k[0]>=s.x&&k[0]+k[2]<=s.x+s.width), Math.abs(g[0][1]-g[1][1])>=6]", I)
    e.js(f"q.s({J(r['mt'])}).fills=[{{fillColor:'#ff0000',fillOpacity:1}}]; await q.settle(1500)", I); c = le(e, I, L); volta(e, I, r['p']); f = le(e, I, L)
    t = e.js(f"const t=q.board({{name:'Tela',w:400,h:300}}); t.appendChild(q.s({J(r['i'])})); await q.settle(); const k=q.comp('Tela',t); await q.settle(); const n=q.inst(k); await q.settle(1500); return q.path(n.id,'Card','Area','Slot content').children.map(x=>x.name).sort()", I)
    e.sel(r['s']); e.lado.get_by_role('button', name='Clear').click(); e.g.wait_for_timeout(1500); g = le(e, I, L)
    cor = [['Botao', 'Solto'], '#ff0000']
    return [('sem marcar, a copia nao recebe', fechado[:2], [padrao, []]), ('marcar no principal chega na copia', marcado, True), ('soltar com o mouse', a[:2], [cheio, ['Botao']]), ('um desfazer', z[:2], [padrao, []]), ('refazer', y[:2], [cheio, ['Botao']]), ('segundo item', b[:2], [cheio, cor[0]]), ('conteudo dentro do slot, com o espacamento dele', geo, [True] * 3), ('principal muda e o conteudo fica', c, [cheio] + cor), ('depois de recarregar', f, [cheio] + cor), ('dentro de outro componente, chega na copia dele', t, cor[0]), ('limpar volta ao padrao', g, [padrao, [], '#ff0000'])]

@caso('V14', 'exportar PNG, JPEG, SVG e PDF')
def v14(e, I):
    r = botao(e, I); e.js("await penpot.waitForSave(20000)", I); W = e.js(f"const s=q.s({J(r['main'])}); return [Math.round(s.width*2),Math.round(s.height*2)]", I); R = []
    for t in ('png', 'jpeg', 'svg', 'pdf'):
        b = e.js(f"const u=await q.s({J(r['main'])}).export({{type:'{t}',scale:2}}); let t=''; for(let j=0;j<u.length;j+=8192) t+=String.fromCharCode(...u.subarray(j,j+8192)); return btoa(t)", I); b = base64.b64decode(b)
        if t in ('png', 'jpeg'): im = Image.open(io.BytesIO(b)).convert('RGB'); R.append((t, [abs(im.size[0] - W[0]) <= 2, abs(im.size[1] - W[1]) <= 2, len(im.getcolors(99999)) > 3], [True] * 3))
        elif t == 'svg': R.append((t, [b'<svg' in b[:400], b'Ok' in b or b'<path' in b], [True, True]))
        else: R.append((t, b[:4].decode('latin1'), '%PDF'))
    return R

PEDIDOS = []
if __name__ == '__main__':
    porta, quer = sys.argv[1], sys.argv[2:]; PEDIDOS = quer or [c[0] for c in C]; e = E2E(porta, 'e2e interface'); print(e.nome); S = {}
    try:
        for ident, tit, f in ([(i, t, f) for i in quer for (j, t, f) in C if i == j] if quer else C):
            t = time.time()
            try: S['n'] = S.get('n', 0) + 1; R = f(e, ident.replace('U', 'E').replace('K', 'W').replace('V', 'F') + ('' if ident not in S else 'r%d' % S['n'])); rui = [x for x in R if x[1] != x[2]]; st = 'OK' if not rui else 'MONTAGEM' if any('controle' in x[0] for x in rui) else 'FALHA'
            except Exception as x: st, rui = 'ERRO', [str(x)[:260].replace('\n', ' ')]; e.foto('erro-' + ident); e.g.keyboard.press('Escape')
            S[ident] = st; print(f'{ident} {st} {time.time()-t:.0f}s {tit}', '' if not rui else json.dumps(rui, ensure_ascii=False), flush=True)
    finally: e.fecha()
    S.pop('n', 0); json.dump(S, open(f'{Q}/e2e/interface-{porta}-{os.getpid()}.json', 'w'))
