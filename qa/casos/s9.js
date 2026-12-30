(()=>{
const PY=String.raw`
import json,re,time
H={'Accept':'application/json','Content-Type':'application/json'}; R='http://localhost:9001/api/rpc/command/'; T='4af8fa17-cddc-8154-8009-2c03e5a2fec0'
def get(c): return json.loads(g.context.request.get(R+c,headers=H).text())
def post(c,**d):
    r=g.context.request.post(R+c,headers=H,data=json.dumps(d)); t=r.text()
    if r.status>=400: raise Exception(c+' '+t[:300])
    try: return json.loads(t)
    except Exception: return None
def projeto(): return [p for p in get('get-projects?team-id='+T) if p['name']=='QA'][0]['id']
def desfaz(n=1,tecla='Control+z'):
    for _ in range(n): g.keyboard.press(tecla); g.wait_for_timeout(2500)
def abrir(fid):
    g.goto('about:blank'); g.goto('http://localhost:9001/#/workspace?team-id='+T+'&file-id='+fid)
    m=g.get_by_text('MCP',exact=True).first; m.wait_for(timeout=40000); g.wait_for_timeout(1500)
    ok=g.get_by_text('MCP connected',exact=True); b=g.get_by_text('Connect',exact=True)
    for _ in range(8):
        m.click(); g.wait_for_timeout(900)
        if ok.count(): break
        if b.count(): b.first.click(timeout=4000); g.wait_for_timeout(2500)
        else: g.keyboard.press('Escape'); g.wait_for_timeout(1200)
    else: raise Exception('MCP nao conectou')
    g.keyboard.press('Escape'); g.wait_for_timeout(1500)
def duplicar_pagina(pid):
    g.get_by_test_id('page-'+pid).click(button='right'); g.wait_for_timeout(500); g.get_by_text('Duplicate',exact=True).first.click(); g.wait_for_timeout(5000)
`;
const py=s=>PY+s, AZUL='#3366ff',VERM='#cc0000',VERDE='#00aa00', cor=x=>[{fillColor:x,fillOpacity:1}];
const salvar=()=>penpot.waitForSave(20000);
// retrato comparavel de uma arvore (sem ids): mudou qualquer coisa que importa, muda o retrato
const foto=(q,id)=>{const o=[],s0=q.s(id); if(!s0) return o; q.walk(s0,(s,d)=>o.push([d,s.name,s.type,Math.round(s.width),Math.round(s.height),q.fill(s)||0,s.hidden,s.type==='text'?[s.characters,s.fontSize]:0,s.type==='board'&&s.flex?[...q.pads(s),...q.gaps(s)]:0,Object.entries(s.tokens||{}).filter(e=>e[1]).sort(),s.isComponentMainInstance(),s.isComponentHead()&&s.isComponentCopyInstance()?(s.component()||{}).name||'?':0])); return o};
const igual=(q,n,a,b)=>{const d=[]; for(let i=0;i<Math.max(a.length,b.length);i++) if(JSON.stringify(a[i])!==JSON.stringify(b[i])) d.push([a[i]||null,b[i]||null]); return q.eq(n+' [obtido, esperado]',d.slice(0,3),[])};
const marcas=(q,id)=>{const o=[]; q.walk(q.s(id),s=>{const t=q.touched(s.id)||[]; if(t.length) o.push([s.name,...t])}); return o};
const tela=(q,c,o={})=>{const s=q.board({name:'Tela',fill:'#ffffff',flex:{gap:8,pad:10,align:'start'}}); const i=q.inst(c,s); q.rect({parent:s,name:'Depois'}); return {tela:s.id,copy:i.id}};
const simples=async q=>{const k=q.comp('Button',q.button({label:'Ok'})); await q.settle(); return {main:k.mainInstance().id,...tela(q,k)}};
const linha=async q=>{const k=q.comp('Button',q.button({label:'Ok'})),g=q.comp('Outro',q.button({name:'Outro',label:'Outra peça',fill:'#884400'})); const b=q.board({name:'Linha',flex:{gap:8,pad:10}}); q.inst(k,b); q.rect({parent:b,name:'Irmao'}); const l=q.comp('Linha',b); await q.settle(); return {main:l.mainInstance().id,base:k.mainInstance().id,outro:g.id,...tela(q,l)}};
const vars=async q=>{const v=await q.variants('Btn',['State'],[[['Default'],q.button({label:'Ok'})],[['Hover'],q.button({label:'Ok por cima',fill:VERDE})]]); await q.settle(); return {main:v.main.Default,...tela(q,q.s(v.main.Default).component())}};
const token=async q=>{await q.tok('color','c',VERM); return simples(q)};
const conjuntos=async q=>{await q.tok('color','c',AZUL); const e=q.set('escuro'); await q.tok('color','c',VERM,e); if(e.active) e.toggleActive(); await q.wt(500); const r=await simples(q); await q.apply(r.main,'c',['fill']); return r};
const mudada=async q=>{const r=await simples(q); q.s(r.copy).fills=cor(VERM); return r};
const cp=(q,c)=>q.s(c.tela).children[0];
let N=0; const id=()=>'S9-'+String(++N).padStart(2,'0');
// uma acao, desfeita com UM Ctrl+Z (ou desfeita e refeita): principal e telas tem de voltar juntos
const U=(title,montar,agir,o={})=>({id:id(),title:(o.refaz?'desfazer e refazer: ':'um só desfazer: ')+title,hint:o.hint||'upstream 12913 / infra: desfazer',kind:o.kind||'probe',steps:[
 async q=>{let p=await q.newPage(o.outra?'base':''),c; if(o.outra){const k=q.comp('Button',q.button({label:'Ok'})); await q.settle(); const p2=await q.newPage('tela'); c={main:k.mainInstance().id,base:p.id,comp:k.id,...tela(q,k)}; p=p2} else c=await montar(q); await q.sync();
  const f=()=>({main:foto(q,c.main),tela:c.tela?foto(q,c.tela):[],mais:o.ler?o.ler(q,c):null}); const antes=f(); if(o.outra==='base') await q.open(c.base); await agir(q,c); await (o.outra?q.syncOff():q.sync()); return {page:p.id,...c,antes,depois:f()}},
 py(`desfaz(${o.vezes||1})`+(o.refaz?`; desfaz(1,'Control+Shift+z')`:'')+(o.outra?'; g.wait_for_timeout(5000)':'')),
 async(q,c)=>{await q.settle(); return {}}],
 check:async(q,c)=>{const mudou=k=>JSON.stringify(c.antes[k])!==JSON.stringify(c.depois[k]); q.ok('a ação mudou alguma coisa',mudou('main')||mudou('tela')||mudou('mais')); const quer=o.refaz?c.depois:o.quer?o.quer(q,c):c.antes; igual(q,'principal',foto(q,c.main),quer.main); if(c.tela) igual(q,'tela',foto(q,c.tela),quer.tela); if(o.ler) q.eq('estado extra',o.ler(q,c),quer.mais); if(c.tela&&o.marcas!==null) q.eq('marcas de override',marcas(q,c.tela),o.marcas||[]); q.valid()}});
const fillMain=async(q,c)=>{q.s(c.main).fills=cor(VERM)}, trocar=async(q,c)=>{cp(q,c).children[0].swapComponent(q.L.components.find(k=>k.id===c.outro))}, variar=async(q,c)=>{cp(q,c).switchVariant(0,'Hover')}, soltar=async(q,c)=>{cp(q,c).detach()}, tokenMain=async(q,c)=>{q.s(c.main).applyToken(q.t('c'),['fill'])};
// a copia acha o proprio principal?
const ligada=(q,c)=>{try{const m=q.s(c.main); return !!m&&m.isComponentMainInstance()&&cp(q,c).component().mainInstance().id===c.main}catch(e){return false}};
const conj=(q)=>q.L.tokens.sets.find(s=>s.name==='escuro-'+q.ID).active;
const pagina=(title,hint,kind,steps,check)=>({id:id(),title,hint,kind,steps,check});

return [
U('cor do principal',simples,fillMain,{kind:'control'}),
U('texto do principal (muda tamanho e empurra o irmão)',simples,async(q,c)=>{q.find(c.main,'Label').characters='Um rótulo bem mais comprido'},{hint:'upstream 13039, 12913'}),
U('padding do principal',simples,async(q,c)=>{q.s(c.main).flex.leftPadding=40}),
U('camada nova no principal',simples,async(q,c)=>{q.rect({parent:q.s(c.main),name:'Novo'})},{hint:'infra: desfazer (a ação desfeita é só o mover para dentro)'}),
U('camada apagada do principal',linha,async(q,c)=>{q.path(c.main,'Irmao').remove()}),
U('principal apagado (as cópias continuam ligadas)',simples,async(q,c)=>{q.s(c.main).remove()},{ler:ligada}),
U('cor da peça de baixo, usada dentro de outro componente',linha,async(q,c)=>{q.s(c.base).fills=cor(VERM)},{ler:(q,c)=>q.fill(c.base)}),
U('cor do principal com as cópias em outra página',null,fillMain,{outra:'base',hint:'auditoria 7 / infra: desfazer'}),
U('mudança só na cópia',simples,async(q,c)=>{cp(q,c).fills=cor(VERM)},{kind:'control'}),
U('duas mudanças seguidas: desfaz só a segunda',simples,async(q,c)=>{q.s(c.main).fills=cor(VERM); await q.sync(); q.s(c.main).flex.leftPadding=40},{quer:(q,c)=>{const t=f=>f.map(l=>l[5]===AZUL?l.map((x,i)=>i===5?VERM:x):l); return {main:t(c.antes.main),tela:t(c.antes.tela)}}}),
U('troca da peça interna da cópia',linha,trocar),
U('troca de variante',vars,variar),
U('token aplicado no principal',token,tokenMain,{hint:'infra: token + desfazer'}),
U('conjunto de tokens ligado (tema escuro)',conjuntos,async(q)=>{q.set('escuro').toggleActive(); await q.wt(1500)},{hint:'infra: token + desfazer / upstream 13081',ler:conj}),
U('cópia solta do componente',simples,soltar),
U('redefinir overrides',mudada,async(q,c)=>{cp(q,c).resetOverrides()},{marcas:[['Button','fill-group']]}),
U('enviar a mudança da cópia para o principal',mudada,async(q,c)=>{cp(q,c).updateMain()},{marcas:[['Button','fill-group']]}),
U('criar componente',async q=>{const b=q.button({label:'Ok'}); await q.settle(); return {main:b.id}},async(q,c)=>{q.L.createComponent([q.s(c.main)])},{kind:'control'}),
U('página dos principais apagada',null,async(q,c)=>{q.pg(c.base).remove()},{outra:'tela',ler:(q,c)=>!!q.pg(c.base)}),
U('cor do principal',simples,fillMain,{refaz:1,kind:'control'}),
U('troca da peça interna da cópia',linha,trocar,{refaz:1,marcas:null}),
U('troca de variante',vars,variar,{refaz:1,marcas:null}),
U('token aplicado no principal',token,tokenMain,{refaz:1}),

// ---- versoes
...[['pelo servidor',0],['pela API, sem sair do arquivo',1]].map(([rot,api])=>pagina(`restaurar versão salva (${rot}): tudo volta e as cópias continuam ligadas`,'upstream 14031 (no próprio arquivo)','probe',[
 async q=>{const p=await q.newPage(); const c=await linha(q); await q.sync(); await salvar(); await penpot.currentFile.saveVersion(q.ID); const antes={main:foto(q,c.main),tela:foto(q,c.tela)}; q.s(c.base).fills=cor(VERM); await q.sync(); cp(q,c).children[0].swapComponent(q.L.components.find(k=>k.id===c.outro)); await q.sync(); await salvar(); const mudou=JSON.stringify(foto(q,c.tela))!==JSON.stringify(antes.tela);
  if(api){const v=(await penpot.currentFile.findVersions()).find(x=>x.label===q.ID); Promise.resolve(v.restore()).catch(()=>{})} return {page:p.id,file:penpot.currentFile.id,rotulo:q.ID,...c,antes,mudou}},
 py(api?`g.wait_for_timeout(8000); abrir(CTX['file'])`:`g.goto('about:blank'); v=[x for x in get('get-file-snapshots?file-id='+CTX['file']) if x.get('label')==CTX['rotulo']][0]; post('restore-file-snapshot',fileId=CTX['file'],id=v['id']); abrir(CTX['file'])`),
 async(q,c)=>{await q.open(c.page); await q.settle(); const volta={main:foto(q,c.main),tela:foto(q,c.tela)}; q.s(c.base).fills=cor(VERDE); await q.sync(); return {volta}}],
 async(q,c)=>{q.ok('havia mudado antes de restaurar',c.mudou); igual(q,'principal restaurado',c.volta.main,c.antes.main); igual(q,'tela restaurada',c.volta.tela,c.antes.tela); q.eq('edição depois de restaurar chega na cópia',q.fill(cp(q,c).children[0]),VERDE); q.eq('sem override',marcas(q,c.tela),[]); q.valid()})),

// ---- paginas
pagina('duplicar página de telas: as cópias da página nova continuam ligadas ao principal','-','probe',[
 async q=>{const a=await q.newPage('base'); const k=q.comp('Button',q.button({label:'Ok'})); await q.settle(); const p=await q.newPage('tela'); const t=tela(q,k); await q.sync(); return {page:p.id,base:a.id,main:k.mainInstance().id,...t}},
 py(`duplicar_pagina(CTX['page'])`),
 async(q,c)=>{const d=penpot.currentFile.pages.find(p=>p.id!==c.page&&p.name.startsWith(q.pg(c.page).name)); if(!d) throw new Error('página não duplicou'); const t2=d.root.children.find(x=>x.name==='Tela'); const iguais=JSON.stringify(foto(q,t2.id))===JSON.stringify(foto(q,c.tela)); await q.open(c.base); q.s(c.main).flex.leftPadding=40; await q.syncOff(); await q.open(d.id); await q.settle(); return {dup:d.id,tela2:t2.id,iguais}}],
 async(q,c)=>{q.eq('página nova igual à original',c.iguais,true); const T2=q.pg(c.dup).getShapeById(c.tela2); for(const [n,t] of [['original',q.pg(c.page).getShapeById(c.tela)],['duplicada',T2]]){const i=t.children[0]; q.eq(n+': padding do principal chegou',q.pads(i)[3],40); q.eq(n+': tela em volta',q.s(t).width,i.width+20+8+20); q.eq(n+': sem override',marcas(q,t),[])} q.valid()}),
pagina('duplicar página com o principal: continua um só principal, a página nova ganha cópia ligada','-','probe',[
 async q=>{const p=await q.newPage('tudo'); const c=await simples(q); await q.sync(); return {page:p.id,...c}},
 py(`duplicar_pagina(CTX['page'])`),
 async(q,c)=>{const d=penpot.currentFile.pages.find(p=>p.id!==c.page&&p.name.startsWith(q.pg(c.page).name)); if(!d) throw new Error('página não duplicou'); const b=d.root.children.find(x=>x.name==='Button'),t2=d.root.children.find(x=>x.name==='Tela'); await q.open(c.page); q.s(c.main).fills=cor(VERM); await q.syncOff(); return {dup:d.id,novo:b&&b.id,tela2:t2&&t2.id}}],
 async(q,c)=>{const D=q.pg(c.dup),b=D.getShapeById(c.novo); q.eq('peça na página nova é cópia',[b.isComponentMainInstance(),b.isComponentCopyInstance()],[false,true]); q.eq('principal é o original',b.component().mainInstance().id,c.main); q.eq('cor chegou nas três cópias',[b,q.pg(c.page).getShapeById(c.tela).children[0],D.getShapeById(c.tela2).children[0]].map(x=>q.fill(x)),[VERM,VERM,VERM]); q.valid()}),
pagina('duplicar página com conjunto de variantes: conjunto novo independente e arquivo válido','-','probe',[
 async q=>{const p=await q.newPage('variantes'); const v=await q.variants('Btn',['State'],[[['Default'],q.button({label:'Ok'})],[['Hover'],q.button({fill:VERDE})]]); await q.settle(); const t=tela(q,q.s(v.main.Default).component()); await q.sync(); return {page:p.id,box:v.box,main:v.main.Default,...t}},
 py(`duplicar_pagina(CTX['page'])`),
 async(q,c)=>{const d=penpot.currentFile.pages.find(p=>p.id!==c.page&&p.name.startsWith(q.pg(c.page).name)); if(!d) throw new Error('página não duplicou'); await q.open(d.id); const b=d.root.children.find(x=>x.name==='Btn'); const m=b.children.find(x=>q.fill(x)===AZUL); m.fills=cor(VERM); await q.syncOff(); return {dup:d.id,box2:b.id,main2:m.id}}],
 async(q,c)=>{const b=q.s(c.box2); q.eq('é conjunto de variantes',b.isVariantContainer(),true); q.eq('duas variantes principais',b.children.map(x=>x.isComponentMainInstance()),[true,true]); q.eq('valores',b.variants.currentValues('State').slice().sort(),['Default','Hover']); q.eq('conjunto original intacto',q.fill(c.main),AZUL); q.eq('cópia original intacta',q.fill(c.copy),AZUL); q.valid()}),
...[0,1].map(volta=>pagina(volta?'página dos principais apagada e componente restaurado: a cópia volta a seguir o principal':'página dos principais apagada: as cópias ficam inteiras e o arquivo válido','upstream 13412','probe',[
 async q=>{const a=await q.newPage('base'); const k=q.comp('Button',q.button({label:'Ok'})); await q.settle(); const p=await q.newPage('tela'); const t=tela(q,k); await q.sync(); const antes=foto(q,t.tela); q.pg(a.id).remove(); await q.syncOff(); const apagado=q.L.deletedComponents.some(x=>x.id===k.id); let main=null; if(volta){q.L.deletedComponents.find(x=>x.id===k.id).restore(); await q.sync(); const m=q.L.components.find(x=>x.id===k.id).mainInstance(); main=m.id; const pm=penpot.currentFile.pages.find(x=>x.getShapeById(m.id)); await q.open(pm.id); q.s(m.id).fills=cor(VERM); await q.syncOff(); await q.open(p.id)} return {page:p.id,base:a.id,...t,comp:k.id,antes,apagado,...(main?{main}:{})}}],
 async(q,c)=>{q.eq('página sumiu',!!q.pg(c.base),false); q.eq('componente foi para os apagados',c.apagado,true); if(volta){q.eq('principal restaurado',q.s(c.main).isComponentMainInstance(),true); q.eq('cópia segue o principal',q.fill(c.copy),VERM)} else igual(q,'tela',foto(q,c.tela),c.antes); q.eq('ainda é cópia',q.s(c.copy).isComponentCopyInstance(),true); q.valid()})),

// ---- arquivo inteiro (por ultimo: saem do arquivo do lote e voltam)
...[['duplicado',`d=post('duplicate-file',fileId=CTX['file'],name='QA dup '+time.strftime('%H%M%S'))['id']`],
 ['exportado e importado',`P=projeto(); r=g.context.request.post(R+'export-binfile',headers=H,data=json.dumps({'fileId':CTX['file'],'type':'include-libraries'}),timeout=45000).text(); u=re.findall(r'assets/by-id/[0-9a-f-]{36}',r.replace('\\\\/','/'))
if not u: raise Exception('export '+r[-300:])
b=g.context.request.get(R.split('/api/')[0]+'/'+u[-1]).body(); sid=post('create-upload-session',totalChunks=1)['sessionId']
r=g.context.request.post(R+'upload-chunk',headers={'Accept':'application/json'},multipart={'session-id':sid,'index':'0','content':{'name':'chunk-0','mimeType':'application/octet-stream','buffer':b}}); assert r.status<300,'chunk '+r.text()[:300]
j=post('create-import-binfile-job',params={'projectId':P,'name':'QA imp'},uploadId=sid)['id']
for _ in range(60):
    r=get('get-job?id='+j)
    if r['status'] in ('completed','failed','cancelled'): break
    g.wait_for_timeout(500)
r=json.dumps(r); u=re.findall(r'[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}',r.split('fileIds')[-1]) if 'fileIds' in r else []
if not u: raise Exception('import '+r[-300:])
d=u[0]`]].map(([rot,faz])=>pagina(`arquivo ${rot}: cópias ligadas ao principal do próprio arquivo novo; original intacto`,'-','probe',[
 async q=>{const p=await q.newPage(); await q.tok('spacing','p',10); const c=await linha(q); await q.apply(c.base,'p',q.PAD); await q.sync(); await salvar(); return {page:p.id,file:penpot.currentFile.id,nome:p.name,...c,antes:foto(q,c.tela)}},
 py(faz+`\nsay(d)`),
 py(`abrir(CTX['ui1'].strip())`),
 async(q,c)=>{if(penpot.currentFile.id===c.file) throw new Error('não abriu o arquivo novo'); const p=penpot.currentFile.pages.find(x=>x.name===c.nome); await q.open(p.id); const t=p.root.children.find(x=>x.name==='Tela'); const foto2=foto(q,t.id),erros=penpot.currentFile.validate().map(e=>e.code); const k=q.L.components.find(x=>x.name==='Button'&&p.getShapeById(x.mainInstance().id)); k.mainInstance().fills=cor(VERM); await q.sync(); await salvar(); const b=q.find(t,'Button'); return {novo:{foto:foto2,erros,cor:q.fill(b),token:q.tk(b,'paddingLeft')||null,conjunto:q.L.tokens.sets.some(s=>s.name==='base-'+q.ID)}}},
 py(`abrir(CTX['file'])`)],
 async(q,c)=>{igual(q,'tela no arquivo novo',c.novo.foto,c.antes); q.eq('arquivo novo válido',c.novo.erros,[]); q.eq('principal novo muda a cópia nova',c.novo.cor,VERM); q.eq('token acompanha',[c.novo.token,c.novo.conjunto],[q.T('p'),true]); igual(q,'original intacto',foto(q,c.tela),c.antes); q.valid()})),
];
})()
