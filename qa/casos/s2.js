(()=>{
// ---- ajudantes (iguais em s1, s2 e s3). Peça padrão: Base (flex, hug) > Label (texto) + Ico (retângulo 20x20)
const cor=c=>[{fillColor:c,fillOpacity:1}];
const traco=o=>[{strokeColor:'#000000',strokeOpacity:1,strokeStyle:'solid',strokeWidth:1,strokeAlignment:'inner',...o}];
const rd=x=>[Math.round(x.width),Math.round(x.height)];
const cantos=x=>[x.borderRadiusTopLeft,x.borderRadiusTopRight,x.borderRadiusBottomRight,x.borderRadiusBottomLeft];
const poePad=(x,p)=>{const f=x.flex; [f.topPadding,f.rightPadding,f.bottomPadding,f.leftPadding]=p};
const peca=(q,o={})=>{const b=q.button({name:'Base',...o}); b.strokes=traco(); q.rect({name:'Ico',w:20,h:20,parent:b}); return b};
const fixa=(w,h,item,wrap)=>q=>{const b=peca(q); b.resize(w,h); if(wrap) b.flex.wrap='wrap'; if(item) q.item(q.find(b,'Ico'),item); return b};
const solta=q=>{const b=q.board({name:'Base',w:200,h:100}); b.strokes=traco(); const r=q.rect({name:'Ico',w:20,h:20,parent:b}); r.parentX=10; r.parentY=10; const t=q.text('Button',{name:'Label',parent:b}); t.parentX=60; t.parentY=10; return b}; // sem layout
// embrulha o componente em N2, N3... Nn (cada um: flex hug, padding 4) e devolve o de fora; P recebe os ids dos principais
const ninho=(q,c,n,P=[])=>{for(let k=2;k<=n;k++){const b=q.board({name:'N'+k,flex:{pad:4}}); q.inst(c,b); c=q.comp('N'+k,b); P.push(c.mainInstance().id)} return c};
const lugar=(n,outra)=>`nível ${n}, cópia ${outra?'em outra página':'na mesma página'}`;
// main = principal da Base; copy = cópia do componente mais externo; mp/page = páginas do principal e da cópia
const cena=async(q,{n=1,outra=false,base=peca,antes,mut})=>{
 const p=await q.newPage(),c=q.comp('Base',base(q)),mid=[],top=ninho(q,c,n,mid); let pc=p; await q.settle(300);
 if(outra) pc=await q.newPage('copias');
 const i=q.inst(top); await q.settle(outra?1500:700); if(outra) await q.open(p.id);
 const x={page:pc.id,mp:p.id,main:c.mainInstance().id,copy:i.id,mid,n};
 if(antes) Object.assign(x,await antes(q,x)||{});
 if(mut){await mut(q,x); outra?await q.syncOff():await q.sync()}
 return x};
const igual=(q,a,b,r='')=>{ // b (dentro da cópia) deve ter a mesma medida de a (principal), e os filhos o mesmo lugar
 q.eq(r+'largura = principal',b.width,a.width,1); q.eq(r+'altura = principal',b.height,a.height,1); const dif=[],g=k=>[k.parentX,k.parentY,k.width,k.height];
 for(const k of a.children||[]){const z=(b.children||[]).find(y=>y.name===k.name); if(!z){dif.push(k.name+' falta'); continue} const u=g(k),v=g(z); if(u.some((y,i)=>Math.abs(y-v[i])>1)) dif.push([k.name,u.map(Math.round),v.map(Math.round)])}
 q.eq(r+'filhos no mesmo lugar e tamanho',dif,[])};
const abraca=(q,copy,n,r='')=>{if(n>1) q.eq(r+'conjunto abraça a peça',q.s(copy).width,q.find(copy,'Base').width+8*(n-1),1)};
const semOv=(q,id,r='')=>{if(!q.raw(id)) return q.ok(r+'atributos crus lidos',false,'get-file sem a peça'); const T=[]; q.walk(q.s(id),x=>{const t=q.touched(x.id); if(t&&t.length) T.push([x.name,t])}); q.eq(r+'sem override',T,[])};
const valido=(q,c)=>{const e=penpot.currentFile.validate(); q.eq('arquivo válido (páginas do caso)',e.filter(x=>[c.page,c.mp].includes(x.pageId)).map(x=>x.code+': '+x.hint),[]); const o=e.filter(x=>!x.pageId); if(o.length) q.note('erros sem página',o.slice(0,3).map(x=>x.code))};
// ---- ajudantes de tokens. Valores compostos (tipografia, sombra) são objetos, que q.tok/q.setTok não aceitam
const cria=async(q,tipo,n,v,set)=>{if(typeof v!=='object') return q.tok(tipo,n,v,set); const s=set||q.set(); s.addToken({type:tipo,name:q.T(n),value:v}); await q.wt(120); return q.t(n,s)};
const religa=async(q,s)=>{s.toggleActive(); await q.wt(700); if(!s.active) s.toggleActive(); await q.settle(1500)}; // propaga
const troca=async(q,V,set)=>{const s=set||q.set(); for(const [n,v] of Object.entries(V)) q.t(n,s).value=typeof v==='object'?v:String(v); await q.wt(300); await religa(q,s)}; // muda um ou mais tokens e propaga uma vez
const tks=(q,x,ps)=>ps.map(p=>q.tk(x,p)??null);
const hug=x=>{const f=x.flex,k=x.children.filter(c=>!c.hidden&&!(c.layoutChild&&c.layoutChild.absolute)),m=c=>c.layoutChild?c.layoutChild.leftMargin+c.layoutChild.rightMargin:0; return f.leftPadding+f.rightPadding+k.reduce((a,c)=>a+c.bounds.width+m(c),0)+f.columnGap*(k.length-1)}; // largura que um flex em linha, hug, deve ter
const TIP=(o={})=>({fontSizes:'14',fontWeight:'400',lineHeight:'1.2',letterSpacing:'0',textCase:'none',textDecoration:'none',...o});
let N=0; const caso=(title,hint,kind,step,check)=>({id:'S2-'+String(++N).padStart(3,'0'),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
// principal da Base + c1 (nível 1, mesma página) + c3 (nível 3, outra página). antes = tokens no principal antes de existir cópia; mut = a mudança
const duas=async(q,{base=peca,antes,mut,outra=true})=>{
 const p=await q.newPage(),c=q.comp('Base',base(q)),m=c.mainInstance(); await q.settle(300); if(antes) await antes(q,q.s(m.id));
 const top=ninho(q,c,3),c1=q.inst(c); await q.settle(); let pc=p; if(outra) pc=await q.newPage('copias'); const c3=q.inst(top); await q.settle(1000); await q.open(p.id);
 const x={page:pc.id,mp:p.id,main:m.id,c1:c1.id,c3:c3.id}; if(mut) Object.assign(x,await mut(q,q.s(m.id),x)||{}); outra?await q.syncOff():await q.sync(); return x};
// lê principal e cópias: get(alvo,q) = want; tokens ps = nome; medidas iguais; sem override
const confere=(q,c,{alvo='Base',get,want,tol=.05,ps,nome,medir=true})=>{
 const m=q.find(c.main,alvo); q.eq('principal: valor',get(m,q),want,tol); if(ps) q.eq('principal: token',tks(q,m,ps),ps.map(()=>nome));
 for(const [r,id] of [['nível 1: ',c.c1],['nível 3: ',c.c3]]){const b=q.find(id,'Base'),x=b&&q.find(b,alvo); if(!q.ok(r+'peça existe',!!x)) continue; q.eq(r+'valor',get(x,q),want,tol); if(ps) q.eq(r+'token',tks(q,x,ps),ps.map(()=>nome)); if(medir) igual(q,q.s(c.main),b,r); semOv(q,id,r)} abraca(q,c.c3,3,'nível 3: ')};
const R=['borderRadiusTopLeft','borderRadiusTopRight','borderRadiusBottomRight','borderRadiusBottomLeft'],PD=['paddingTop','paddingRight','paddingBottom','paddingLeft'];
const fil=(x,q)=>q.fill(x),pads=(x,q)=>q.pads(x),gaps=(x,q)=>q.gaps(x),raio=x=>cantos(x),esp=(x,q)=>q.stroke(x)[1],P4=n=>[n,n,n,n];
// [rótulo, tipo do token, propriedades, valor 1, valor 2, leitura, esperado, extras{alvo,base,tol,hint,dep}]; dep = testar também "aplicar com cópias já existentes"
const tipos=[
 ['cor no preenchimento','color',['fill'],'#112233','#aabbcc',fil,'#aabbcc',{dep:1}],
 ['cor no contorno','color',['strokeColor'],'#112233','#aabbcc',(x,q)=>q.stroke(x)[0],'#aabbcc'],
 ['cor no texto','color',['fill'],'#112233','#aabbcc',fil,'#aabbcc',{alvo:'Label'}],
 ['raio nos 4 cantos','borderRadius',R,4,12,raio,P4(12),{dep:1}],
 ['padding nos 4 lados','spacing',PD,8,20,pads,P4(20),{dep:1}],
 ['padding só à esquerda','spacing',['paddingLeft'],8,40,pads,[6,12,6,40],{hint:'armadilha: lado único'}],
 ['gap entre colunas','spacing',['columnGap'],6,16,gaps,[4,16],{hint:'auditoria #known1',dep:1}],
 ['margem do filho','spacing',['marginLeft'],5,18,x=>x.layoutChild.leftMargin,18,{alvo:'Ico',dep:1}],
 ['largura do filho','sizing',['width'],30,56,x=>Math.round(x.width),56,{alvo:'Ico',dep:1}],
 ['largura da raiz','sizing',['width'],200,260,x=>Math.round(x.width),260,{base:fixa(180,60)}],
 ['largura máxima do filho','sizing',['layoutItemMaxW'],40,70,x=>[x.layoutChild.maxWidth,Math.round(x.width)],[70,70],{alvo:'Ico',base:fixa(300,60,{h:'fill'})}],
 ['largura mínima do filho','sizing',['layoutItemMinW'],40,70,x=>[x.layoutChild.minWidth,Math.round(x.width)],[70,70],{alvo:'Ico',base:fixa(100,60,{h:'fill'})}],
 ['espessura do contorno','borderWidth',['strokeWidth'],2,5,esp,5],
 ['espessura só embaixo','borderWidth',['strokeWidthBottom'],2,5,x=>x.strokes[0].strokeWidthBottom,5],
 ['dimensão na posição x do filho','dimension',['x'],10,30,x=>Math.round(x.parentX),30,{alvo:'Ico',base:solta}],
 ['opacidade','opacity',['opacity'],'0.9','0.4',x=>x.opacity,.4,{tol:.01}],
 ['rotação do filho','rotation',['rotation'],10,45,x=>Math.round(x.rotation),45,{alvo:'Ico'}],
 ['número na altura da linha','number',['lineHeight'],'1.5','2',x=>parseFloat(x.lineHeight),2,{alvo:'Label',hint:'documentado; falta em index.d.ts'}],
 ['sombra','shadow',['shadow'],[{color:'#000000',inset:'false',offsetX:'1',offsetY:'1',spread:'0',blur:'2'}],[{color:'#ff0000',inset:'false',offsetX:'3',offsetY:'5',spread:'1',blur:'8'}],x=>x.shadows.map(s=>[s.offsetX,s.offsetY,s.blur,s.spread,s.color.color]),[[3,5,8,1,'#ff0000']]],
 ['tamanho da fonte','fontSizes',['fontSize'],14,24,x=>parseFloat(x.fontSize),24,{alvo:'Label',dep:1}],
 ['peso da fonte','fontWeights',['fontWeight'],'400','700',x=>String(x.fontWeight),'700',{alvo:'Label'}],
 ['família da fonte','fontFamilies',['fontFamilies'],'sourcesanspro','Roboto',x=>x.fontFamily,'Roboto',{alvo:'Label'}],
 ['espaço entre letras','letterSpacing',['letterSpacing'],1,4,x=>parseFloat(x.letterSpacing),4,{alvo:'Label'}],
 ['caixa do texto','textCase',['textCase'],'lowercase','uppercase',x=>x.textTransform,'uppercase',{alvo:'Label',hint:'auditoria 2',dep:1}],
 ['decoração do texto','textDecoration',['textDecoration'],'strike-through','underline',x=>x.textDecoration,'underline',{alvo:'Label',hint:'auditoria 2',dep:1}],
 ['tipografia composta','typography',['typography'],TIP(),TIP({fontSizes:'22',fontWeight:'700',textCase:'uppercase',textDecoration:'underline'}),x=>[String(x.fontSize),String(x.fontWeight),x.textTransform,x.textDecoration],['22','700','uppercase','underline'],{alvo:'Label',dep:1}]];
const muda=([k,t,ps,v1,v2,get,want,o={}])=>caso(`token de ${k}: muda o valor, cópias seguem`,o.hint||(/padding|largura|fonte/.test(k)?'upstream 13536':'-'),k==='cor no preenchimento'||k==='raio nos 4 cantos'?'control':'probe',
 async q=>duas(q,{base:o.base,antes:async(q,m)=>{await cria(q,t,'a',v1); await q.apply(q.find(m,o.alvo||'Base'),'a',ps)},mut:q=>troca(q,{a:v2})}),
 async(q,c)=>confere(q,c,{alvo:o.alvo,get,want,tol:o.tol,ps,nome:q.T('a')}));
const depois=([k,t,ps,v1,v2,get,want,o])=>caso(`token de ${k} aplicado quando já há cópias`,(o.hint?o.hint+' / ':'')+'token novo em principal com cópias',k==='cor no preenchimento'?'control':'probe',
 async q=>duas(q,{base:o.base,mut:async(q,m)=>{await cria(q,t,'a',v2); await q.apply(q.find(m,o.alvo||'Base'),'a',ps)}}),
 async(q,c)=>confere(q,c,{alvo:o.alvo,get,want,tol:o.tol,ps,nome:q.T('a')}));
const J=(q,n)=>'{'+q.T(n)+'}';
const preenche=(tipo,ps,V,alvo)=>async(q,m)=>{for(const [n,v] of Object.entries(V)) await cria(q,tipo,n,typeof v==='function'?v(q):v); await q.apply(q.find(m,alvo||'Base'),Object.keys(V).pop(),ps)}; // cria os tokens de V e aplica o último
const cadeia=(title,tipo,ps,V,novo,get,want,o={})=>caso(title,o.hint||'aliases e contas',o.kind||'probe',async q=>duas(q,{antes:preenche(tipo,ps,V,o.alvo),mut:q=>troca(q,novo)}),async(q,c)=>confere(q,c,{alvo:o.alvo,get,want,ps,nome:q.T(Object.keys(V).pop())}));
// dois conjuntos com o mesmo nome de token: claro (primeiro) e escuro (último, vence)
const doisSets=async(q,m,ps=['fill'],a='#eeeeee',b='#222222',tipo='color')=>{await cria(q,tipo,'fundo',a,q.set('claro')); await cria(q,tipo,'fundo',b,q.set('escuro')); await q.apply(m,'fundo',ps)};
const cj=(title,mut,want,o={})=>caso(title,o.hint||'conjuntos: o último da lista vence',o.kind||'probe',async q=>duas(q,{antes:o.antes||(async(q,m)=>doisSets(q,m)),mut}),async(q,c)=>confere(q,c,{get:o.get||fil,want,ps:o.ps||['fill'],nome:q.T(o.nome||'fundo')}));
const desliga=async(q,n)=>{const s=q.set(n); s.toggleActive(); await q.settle(1500)};
const tema=async(q,grupo,nome,sets)=>{const cat=q.L.tokens; cat.addTheme({group:grupo+'-'+q.ID,name:nome}); await q.wt(200); for(const s of sets){cat.themes.find(t=>t.group===grupo+'-'+q.ID&&t.name===nome).addSet(s); await q.wt(200)}};
const usa=(q,grupo,nome)=>{q.L.tokens.themes.find(t=>t.group===grupo+'-'+q.ID&&t.name===nome).active=true};
// ---- interface: aba Tokens, conjunto CTX.tset, seção CTX.tsec, token CTX.tn, menu do botão direito
const UI=(menu,resto)=>`
try:
    g.get_by_role('tab',name='Tokens').first.click(); g.wait_for_timeout(700)
    g.get_by_test_id('tokens-set-item').filter(has_text=CTX['tset']).first.click(); g.wait_for_timeout(500)
    sec=g.get_by_test_id('section-'+CTX['tsec']); p=sec.get_by_role('button',name=CTX['tn'])
    for _ in range(6):
        if p.count(): break
        b=sec.locator('button[aria-expanded="false"]')
        if b.count(): b.first.click()
        g.wait_for_timeout(500)
    p.first.click(button='right',timeout=5000); g.wait_for_timeout(400)
    g.get_by_test_id('tokens-context-menu-for-token').get_by_text('${menu}').click(timeout=5000)
${resto.split('\n').map(l=>'    '+l).join('\n')}
    g.wait_for_timeout(2500)
finally:
    g.keyboard.press('Escape'); g.get_by_role('tab',name='Layers').first.click(timeout=5000)`;
const MODAL="M=g.get_by_test_id('token-update-create-modal'); M.wait_for(timeout=8000)\n";
const uiNome=UI('Edit token',MODAL+"M.get_by_label('Name').first.fill(CTX['novo']); M.get_by_role('button',name='Save').click(timeout=5000)\nX=g.get_by_test_id('token-remapping-modal'); X.wait_for(timeout=8000); X.get_by_role('button',name='Remap tokens').click()");
const uiValor=UI('Edit token',MODAL+"v=M.get_by_role('combobox',name='Value'); v=v if v.count() else M.get_by_role('textbox',name='Value')\nv.first.fill(CTX['novoValor']); g.wait_for_timeout(300); M.get_by_label('Name').first.click(); M.get_by_role('button',name='Save').click(timeout=5000)");
const uiApaga=UI('Delete token','g.wait_for_timeout(600)');
const alvoUI=(q,set,n,sec)=>({tset:set+'-'+q.ID,tn:q.T(n),tsec:sec}); const espera=async q=>{await q.syncOff(); return {}};
const digita=(title,hint,tipo,ps,V,mut,get,want,left,o={})=>caso(title,hint,'probe',async q=>duas(q,{antes:preenche(tipo,ps,V,o.alvo),mut:async(q,m)=>{mut(q.find(m,o.alvo||'Base')); await q.sync(); await troca(q,o.novo)}}), // valor digitado por cima do token; depois o token muda
 async(q,c)=>{confere(q,c,{alvo:o.alvo,get,want}); for(const [r,id] of [['principal',c.main],['nível 1',c.c1],['nível 3',c.c3]]) q.eq(r+': tokens que sobram',tks(q,q.find(q.find(id,'Base'),o.alvo||'Base'),ps),left(q))});
// variantes Default/Hover; tokens por variante; devolve ids
const vari=async(q,tk)=>{const p=await q.newPage(); const v=await q.variants('Btn',['State'],[[['Default'],peca(q)],[['Hover'],peca(q)]]); if(tk) await tk(q,v.main); await q.settle(); return {page:p.id,mp:p.id,v:v.main}};
const copiaDe=(q,pg)=>q.pg(pg).root.children.find(x=>x.isComponentCopyInstance()); // a troca de variante cria outra peça: procurar de novo
const porEstado=async(q,m)=>{await cria(q,'color','a','#0000aa'); await cria(q,'color','b','#00aa00'); await q.apply(m.Default,'a',['fill']); await q.apply(m.Hover,'b',['fill'])};
const rotulo=(tipo,ps,v)=>async(q,m)=>{await cria(q,tipo,'t',v); for(const k of ['Default','Hover']) await q.apply(q.find(m[k],'Label'),'t',ps)};
const trocaVar=(title,hint,kind,tk,ov,fim,check)=>caso(title,hint,kind,async q=>{const x=await vari(q,tk); q.inst(q.s(x.v.Default).component()); await q.settle(); if(ov){await ov(q,copiaDe(q,x.page)); await q.settle()} copiaDe(q,x.page).switchVariant(0,'Hover'); await q.settle(1200); if(fim) await fim(q); return {...x,copy:copiaDe(q,x.page).id}},check);
const foraPagina=(title,hint,prep,V,check)=>caso(title,hint,'probe',async q=>{const p1=await q.newPage('aberta'),p2=await q.newPage('principais'); const c=q.comp('Base',peca(q)); await prep(q,q.s(c.mainInstance().id)); const c2=q.inst(c); await q.settle(); await q.open(p1.id); const c1=q.inst(c); await q.settle(1000); await troca(q,V); await q.syncOff(); return {page:p2.id,mp:p1.id,main:c.mainInstance().id,c1:c1.id,c2:c2.id,larguraAntesDeAbrir:q.size(c.mainInstance().id)[0]}},check);
const resto=()=>[
 cadeia('alias de alias: muda a origem','spacing',PD,{a:8,b:q=>J(q,'a'),c:q=>J(q,'b')},{a:20},pads,P4(20)),
 cadeia('conta com token: {a} * 2 + 4','spacing',PD,{a:4,c:q=>J(q,'a')+' * 2 + 4'},{a:10},pads,P4(24)),
 cadeia('arredondamento: round({a} * 1.5)','spacing',PD,{a:4,c:q=>`round(${J(q,'a')} * 1.5)`},{a:5},pads,P4(8)),
 cadeia('alias de cor','color',['fill'],{base:'#112233',c:q=>J(q,'base')},{base:'#aabbcc'},fil,'#aabbcc',{kind:'control'}),
 caso('tipografia composta que cita um token de tamanho','aliases dentro de composto','probe',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'fontSizes','tam',14); await cria(q,'typography','titulo',TIP({fontSizes:J(q,'tam')})); await q.apply(q.find(m,'Label'),'titulo',['typography'])},mut:q=>troca(q,{tam:24})}),
  async(q,c)=>confere(q,c,{alvo:'Label',get:x=>parseFloat(x.fontSize),want:24,ps:['typography'],nome:q.T('titulo')})),
 cj('dois conjuntos ativos: vale o último',null,'#222222',{kind:'control'}),
 cj('desligar o último conjunto volta ao primeiro',q=>desliga(q,'escuro'),'#eeeeee'),
 cj('mudar o token encoberto não altera nada',q=>troca(q,{fundo:'#ff0000'},q.set('claro')),'#222222',{kind:'control'}),
 cj('alias semântico troca de conjunto primitivo',q=>desliga(q,'escuro'),'#eeeeee',{antes:async(q,m)=>{await cria(q,'color','fundo','#eeeeee',q.set('claro')); await cria(q,'color','fundo','#222222',q.set('escuro')); await cria(q,'color','cartao',J(q,'fundo'),q.set('semantico')); await q.apply(m,'cartao',['fill'])},nome:'cartao'}),
 cj('desligar o último conjunto: padding e medidas voltam',q=>desliga(q,'escuro'),P4(8),{antes:(q,m)=>doisSets(q,m,PD,8,24,'spacing'),get:pads,ps:PD,hint:'upstream 13536'}),
 caso('renomear token pela API: peças acompanham','auditoria 14','probe',async q=>duas(q,{antes:preenche('color',['fill'],{velho:'#112233'}),mut:q=>{q.t('velho').name=q.T('novo')}}),async(q,c)=>confere(q,c,{get:fil,want:'#112233',ps:['fill'],nome:q.T('novo')})),
 caso('renomear token pela API: alias acompanha','auditoria 14','probe',async q=>duas(q,{antes:preenche('color',['fill'],{velho:'#112233',c:q=>J(q,'velho')}),mut:async q=>{q.t('velho').name=q.T('novo'); await q.settle(); await troca(q,{novo:'#aabbcc'}); return {alias:q.t('c').value}}}),async(q,c)=>{q.eq('referência do alias',c.alias,'{'+q.T('novo')+'}'); confere(q,c,{get:fil,want:'#aabbcc',ps:['fill'],nome:q.T('c')})}),
 caso('renomear token pela interface, com remapeamento','auditoria 14','control',[async q=>({...await duas(q,{antes:preenche('spacing',PD,{velho:12})}),...alvoUI(q,'base','velho','spacing'),novo:q.T('novo')}),uiNome,espera],async(q,c)=>confere(q,c,{get:pads,want:P4(12),ps:PD,nome:q.T('novo')})),
 caso('renomear pela interface: o conjunto escuro com o mesmo nome continua valendo','auditoria 14','probe',[async q=>({...await duas(q,{antes:(q,m)=>doisSets(q,m)}),...alvoUI(q,'claro','fundo','color'),novo:q.T('novo')}),uiNome,espera],async(q,c)=>confere(q,c,{get:fil,want:'#222222',ps:['fill'],nome:q.T('novo')})),
 caso('mudar o valor do token pela interface','caminho normal do usuário','control',[async q=>({...await duas(q,{antes:preenche('spacing',PD,{velho:12})}),...alvoUI(q,'base','velho','spacing'),novoValor:'30'}),uiValor,espera],async(q,c)=>confere(q,c,{get:pads,want:P4(30),ps:PD,nome:q.T('velho')})),
 caso('mudar token.value pela API, sem mais nada','upstream 13517 / 13454','probe',async q=>duas(q,{antes:preenche('color',['fill'],{a:'#112233'}),mut:q=>{q.t('a').value='#aabbcc'}}),async(q,c)=>confere(q,c,{get:fil,want:'#aabbcc',ps:['fill'],nome:q.T('a')})),
 caso('apagar token sem substituto: o valor fica','apagar token','control',async q=>duas(q,{antes:preenche('color',['fill'],{a:'#112233'}),mut:q=>q.t('a').remove()}),async(q,c)=>{confere(q,c,{get:fil,want:'#112233'}); q.note('nome do token depois de apagar',[q.tk(c.main,'fill'),q.tk(c.c1,'fill')])}),
 cj('apagar token pela API: vale o do outro conjunto',q=>q.t('fundo',q.set('escuro')).remove(),'#eeeeee',{hint:'upstream 13083'}),
 caso('apagar token pela interface: vale o do outro conjunto','upstream 13083','probe',[async q=>({...await duas(q,{antes:(q,m)=>doisSets(q,m)}),...alvoUI(q,'escuro','fundo','color')}),uiApaga,espera],async(q,c)=>confere(q,c,{get:fil,want:'#eeeeee',ps:['fill'],nome:q.T('fundo')})),
 cj('apagar o conjunto inteiro: vale o do outro',q=>q.set('escuro').remove(),'#eeeeee',{hint:'upstream 12061 (versão pequena)'}),
 // ---- tokens diferentes com o mesmo valor na mesma peça
 caso('raio e contorno, mesmo valor: os dois mudam juntos','auditoria 5','probe',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'borderRadius','r',4); await cria(q,'borderWidth','w',4); await q.apply(m,'r',R); await q.apply(m,'w',['strokeWidth'])},mut:q=>troca(q,{r:8,w:8})}),async(q,c)=>confere(q,c,{get:(x,q)=>({raio:raio(x),contorno:esp(x,q)}),want:{raio:P4(8),contorno:8}})),
 caso('raio passa a valer o mesmo que o contorno','auditoria 5','probe',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'borderRadius','r',12); await cria(q,'borderWidth','w',3); await q.apply(m,'r',R); await q.apply(m,'w',['strokeWidth'])},mut:q=>troca(q,{r:3})}),async(q,c)=>confere(q,c,{get:(x,q)=>({raio:raio(x),contorno:esp(x,q)}),want:{raio:P4(3),contorno:3}})),
 caso('raio e contorno com valores diferentes','par de controle da auditoria 5','control',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'borderRadius','r',4); await cria(q,'borderWidth','w',2); await q.apply(m,'r',R); await q.apply(m,'w',['strokeWidth'])},mut:q=>troca(q,{r:8,w:5})}),async(q,c)=>confere(q,c,{get:(x,q)=>({raio:raio(x),contorno:esp(x,q)}),want:{raio:P4(8),contorno:5}})),
 caso('altura, padding e gap com o mesmo valor','auditoria 5 e 19','probe',async q=>duas(q,{base:fixa(180,60),antes:async(q,m)=>{await cria(q,'sizing','l',40); await cria(q,'spacing','p',40); await cria(q,'spacing','g',40); await q.apply(m,'l',['height']); await q.apply(m,'p',['paddingLeft','paddingRight']); await q.apply(m,'g',['columnGap'])},mut:q=>troca(q,{l:50,p:50,g:50})}),async(q,c)=>{const get=(x,q)=>({altura:Math.round(x.height),pad:[x.flex.leftPadding,x.flex.rightPadding],gap:x.flex.columnGap}); confere(q,c,{get,want:{altura:50,pad:[50,50],gap:50}}); q.note('padding cru (chaves estranhas?)',q.raw(c.c1)?.layoutPadding)}),
 caso('um único token de dimensão em raio, contorno e padding','auditoria 5','probe',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'dimension','d',4); await q.apply(m,'d',R); await q.apply(m,'d',['strokeWidth']); await q.apply(m,'d',PD)},mut:q=>troca(q,{d:10})}),async(q,c)=>confere(q,c,{get:(x,q)=>({raio:raio(x),contorno:esp(x,q),pad:q.pads(x)}),want:{raio:P4(10),contorno:10,pad:P4(10)}})),
 caso('preenchimento e contorno com a mesma cor','par de controle da auditoria 5','control',async q=>duas(q,{antes:async(q,m)=>{await cria(q,'color','a','#112233'); await cria(q,'color','b','#112233'); await q.apply(m,'a',['fill']); await q.apply(m,'b',['strokeColor'])},mut:q=>troca(q,{a:'#aabbcc',b:'#aabbcc'})}),async(q,c)=>confere(q,c,{get:(x,q)=>[q.fill(x),q.stroke(x)[0]],want:['#aabbcc','#aabbcc']})),
 // ---- principal em página que não está aberta
 foraPagina('margem com token, peça em página fechada','auditoria 6',async(q,m)=>{await cria(q,'spacing','a',5); await q.apply(q.find(m,'Ico'),'a',['marginLeft'])},{a:30},async(q,c)=>{for(const [r,id] of [['principal',c.main],['cópia na página fechada',c.c2],['cópia na página aberta',c.c1]]) q.eq(r,q.find(id,'Ico').layoutChild.leftMargin,30)}),
 foraPagina('padding com token, peça em página fechada: hug se ajusta','auditoria 7 e 18 / upstream 13536',async(q,m)=>{await cria(q,'spacing','a',8); await q.apply(m,'a',PD)},{a:30},async(q,c)=>{q.note('largura do principal antes de abrir a página',c.larguraAntesDeAbrir); for(const [r,id] of [['principal',c.main],['cópia na página fechada',c.c2],['cópia na página aberta',c.c1]]){q.eq(r+': padding',q.pads(id),P4(30)); q.eq(r+': largura',q.s(id).width,hug(q.s(id)),1)}}),
 foraPagina('tamanho de fonte com token, peça em página fechada: hug se ajusta','auditoria 7 / upstream 13536',async(q,m)=>{await cria(q,'fontSizes','a',14); await q.apply(q.find(m,'Label'),'a',['fontSize'])},{a:32},async(q,c)=>{const w=q.find(c.c1,'Label').width; for(const [r,id] of [['principal',c.main],['cópia na página fechada',c.c2],['cópia na página aberta',c.c1]]){q.eq(r+': largura do texto',q.find(id,'Label').width,w,1); q.eq(r+': largura',q.s(id).width,hug(q.s(id)),1)}}),
 caso('principal com medida velha não estraga a cópia certa','auditoria 18','probe',async q=>{const p1=await q.newPage('copias'),p2=await q.newPage('principais'); const c=q.comp('Base',peca(q)); await cria(q,'spacing','a',8); await q.apply(c.mainInstance().id,'a',PD); await q.settle(); await q.open(p1.id); const i=q.inst(c); await q.settle(1000); await troca(q,{a:30}); await q.syncOff(); const w=q.s(i.id).width; await q.open(p2.id); q.s(c.mainInstance().id).fills=cor('#ff0000'); await q.syncOff(); return {page:p1.id,mp:p2.id,main:c.mainInstance().id,copy:i.id,antes:w}},
  async(q,c)=>{q.eq('cor chegou',q.fill(c.copy),'#ff0000'); q.eq('largura antes da sincronização',c.antes,hug(q.s(c.copy)),1); q.eq('largura da cópia',q.s(c.copy).width,hug(q.s(c.copy)),1); q.eq('largura do principal',q.s(c.main).width,hug(q.s(c.main)),1)}),
 // ---- trocar, tirar e digitar por cima
 caso('token do principal trocado por outro','-','probe',async q=>duas(q,{antes:preenche('spacing',PD,{b:16,a:8}),mut:(q,m)=>q.apply(m,'b',PD)}),async(q,c)=>confere(q,c,{get:pads,want:P4(16),ps:PD,nome:q.T('b')})),
 caso('token de gap trocado por outro','auditoria #known1','probe',async q=>duas(q,{antes:preenche('spacing',['columnGap'],{b:16,a:8}),mut:(q,m)=>q.apply(m,'b',['columnGap'])}),async(q,c)=>confere(q,c,{get:gaps,want:[4,16],ps:['columnGap'],nome:q.T('b')})),
 caso('token retirado do principal: cópias perdem o vínculo e ficam com o valor','-','probe',async q=>duas(q,{antes:preenche('spacing',PD,{a:8}),mut:async(q,m)=>{for(const v of [9,8]) {for(const k of ['topPadding','rightPadding','bottomPadding','leftPadding']) m.flex[k]=v; await q.sync()} await troca(q,{a:20})}}),async(q,c)=>{confere(q,c,{get:pads,want:P4(8)}); for(const id of [c.main,c.c1,q.find(c.c3,'Base').id]) q.eq('sem token',tks(q,id,PD),[null,null,null,null])}),
 digita('padding digitado por cima do token, só um lado','valor digitado solta o token','spacing',PD,{a:8},m=>{m.flex.leftPadding=30},pads,[20,20,20,30],q=>[q.T('a'),q.T('a'),q.T('a'),null],{novo:{a:20}}),
 digita('gap digitado por cima do token','auditoria 13','spacing',['columnGap'],{a:8},m=>{m.flex.columnGap=30},gaps,[4,30],()=>[null],{novo:{a:16}}),
 digita('cor digitada por cima do token','valor digitado solta o token','color',['fill'],{a:'#112233'},m=>{m.fills=cor('#ff0000')},fil,'#ff0000',()=>[null],{novo:{a:'#aabbcc'}}),
 digita('raio de um canto digitado por cima do token','valor digitado solta o token','borderRadius',R,{a:8},m=>{m.borderRadiusTopLeft=30},raio,[30,16,16,16],q=>[null,q.T('a'),q.T('a'),q.T('a')],{novo:{a:16}}),
 digita('tamanho da fonte digitado por cima do token','valor digitado solta o token','fontSizes',['fontSize'],{a:14},x=>{x.fontSize='30'},x=>parseFloat(x.fontSize),30,()=>[null],{alvo:'Label',novo:{a:20}}),
 caso('margem com token na raiz de uma cópia sobrevive a mudança no principal','auditoria 9','probe',async q=>{const p=await q.newPage(); const c=q.comp('Base',peca(q)); await cria(q,'spacing','a',14); const t=q.board({name:'Tela',flex:{}}); const i=q.inst(c,t); await q.settle(); await q.apply(i.id,'a',['marginLeft']); await q.settle(); c.mainInstance().fills=cor('#ff0000'); await q.sync(); return {page:p.id,main:c.mainInstance().id,copy:i.id}},
  async(q,c)=>{q.eq('cor herdada',q.fill(c.copy),'#ff0000'); q.eq('margem',q.s(c.copy).layoutChild.leftMargin,14); q.eq('token da margem',q.tk(c.copy,'marginLeft'),q.T('a'))}),
 caso('aplicar token a peça de página fechada: aplica ou avisa','auditoria 16','probe',async q=>{const x=await cena(q,{}); await cria(q,'color','a','#aabbcc'); const p2=await q.newPage('outra'); let erro=''; try{q.t('a').applyToShapes([q.s(x.main)],['fill'])}catch(e){erro=String(e).slice(0,200)} await q.settle(); await q.open(x.page); return {...x,p2:p2.id,aviso:erro}},async(q,c)=>{q.note('erro',c.aviso); q.ok('aplicou ou deu erro',!!c.aviso||q.tk(c.main,'fill')===q.T('a'))}),
 // ---- tokens e variantes
 trocaVar('trocar de variante traz o token da outra','tokens com variantes','control',porEstado,null,null,async(q,c)=>{q.eq('cor',q.fill(c.copy),'#00aa00'); q.eq('token',q.tk(c.copy,'fill'),q.T('b')); semOv(q,c.copy)}),
 trocaVar('trocar de variante e depois mudar o token dela','tokens com variantes','probe',porEstado,null,q=>troca(q,{b:'#aabbcc'}),async(q,c)=>{q.eq('cor',q.fill(c.copy),'#aabbcc'); q.eq('token',q.tk(c.copy,'fill'),q.T('b')); igual(q,q.s(c.v.Hover),q.s(c.copy))}),
 trocaVar('cor do texto alterada na cópia sobrevive à troca de variante','auditoria 3','probe',rotulo('color',['fill'],'#ffffff'),(q,i)=>{q.find(i,'Label').fills=cor('#ff0000')},null,async(q,c)=>{q.eq('cor do texto',q.fill(q.find(c.copy,'Label')),'#ff0000'); q.eq('sem token',q.tk(q.find(c.copy,'Label'),'fill')??null,null)}),
 trocaVar('tamanho de fonte alterado na cópia sobrevive à troca de variante','auditoria 3 / upstream 13909','probe',rotulo('fontSizes',['fontSize'],14),(q,i)=>{q.find(i,'Label').fontSize='22'},null,async(q,c)=>{q.eq('tamanho',String(q.find(c.copy,'Label').fontSize),'22'); q.eq('sem token',q.tk(q.find(c.copy,'Label'),'fontSize')??null,null)}),
 trocaVar('texto com token e conteúdo alterado sobrevive à troca de variante','auditoria 3 / upstream 12284','probe',rotulo('fontSizes',['fontSize'],14),(q,i)=>{q.find(i,'Label').characters='Salvar'},q=>troca(q,{t:20}),async(q,c)=>{const t=q.find(c.copy,'Label'); q.eq('texto',t.characters,'Salvar'); q.eq('tamanho segue o token',String(t.fontSize),'20'); q.eq('token',q.tk(t,'fontSize'),q.T('t')); q.eq('largura da cópia',q.s(c.copy).width,hug(q.s(c.copy)),1)}),
 caso('variante trocada dentro de um cartão, depois o token muda','tokens com variantes, nível 2','probe',async q=>{const x=await vari(q,porEstado); const b=q.board({name:'Card',flex:{pad:4}}); q.inst(q.s(x.v.Default).component(),b); const c=q.comp('Card',b),i=q.inst(c); await q.settle(); q.s(i.id).children[0].switchVariant(0,'Hover'); await q.settle(1200); await troca(q,{b:'#aabbcc'}); return {...x,copy:i.id}},async(q,c)=>{const d=q.s(c.copy).children[0]; q.eq('cor',q.fill(d),'#aabbcc'); q.eq('token',q.tk(d,'fill'),q.T('b')); q.eq('conjunto abraça a peça',q.s(c.copy).width,d.width+8,1)}),
 // ---- temas (por último no arquivo: ativar um tema desliga os conjuntos fora dele)
 cj('trocar de tema claro para escuro',async q=>{await tema(q,'modo','claro',[q.set('claro')]); await tema(q,'modo','escuro',[q.set('escuro')]); usa(q,'modo','claro'); await q.settle(1500); usa(q,'modo','escuro')},'#222222',{hint:'temas'}),
 cj('trocar de tema escuro para claro',async q=>{await tema(q,'modo','claro',[q.set('claro')]); await tema(q,'modo','escuro',[q.set('escuro')]); usa(q,'modo','escuro'); await q.settle(1500); usa(q,'modo','claro')},'#eeeeee',{hint:'temas'}),
 cj('trocar de tema 5 vezes sem pausa: vale o último',async q=>{await tema(q,'modo','claro',[q.set('claro')]); await tema(q,'modo','escuro',[q.set('escuro')]); for(const n of ['claro','escuro','claro','escuro','claro']) usa(q,'modo',n); await q.settle(3000)},'#eeeeee',{hint:'upstream 13081 / 13082'}),
 caso('dois grupos de temas independentes: modo e densidade','temas','probe',async q=>duas(q,{antes:async(q,m)=>{await doisSets(q,m); await cria(q,'spacing','esp',8,q.set('compacto')); await cria(q,'spacing','esp',24,q.set('amplo')); await q.apply(m,'esp',PD)},mut:async q=>{for(const [g,n] of [['modo','claro'],['modo','escuro'],['dens','compacto'],['dens','amplo']]) await tema(q,g,n,[q.set(n)]); usa(q,'modo','claro'); usa(q,'dens','compacto'); await q.settle(1500); usa(q,'dens','amplo')}}),async(q,c)=>confere(q,c,{get:(x,q)=>[q.fill(x),...q.pads(x)],want:['#eeeeee',24,24,24,24]}))];
return [...tipos.map(muda),...tipos.filter(t=>t[7]&&t[7].dep).map(depois),...resto()];
})()
