(()=>{
// Bibliotecas em arquivos separados. Cada caso cria os seus arquivos "QA lib ..." pela API, edita-os abrindo de verdade
// e volta ao arquivo do lote. O primeiro passo nao depende de onde o caso anterior parou: acha o lote pelo nome.
const PY=String.raw`
import json,time,os
H={'Accept':'application/json','Content-Type':'application/json'}; R='http://localhost:9001/api/rpc/command/'; T='4af8fa17-cddc-8154-8009-2c03e5a2fec0'
def get(c): return json.loads(g.context.request.get(R+c,headers=H).text())
def post(c,**d):
    r=g.context.request.post(R+c,headers=H,data=json.dumps(d)); t=r.text()
    if r.status>=400: raise Exception(c+' '+t[:300])
    try: return json.loads(t)
    except Exception: return None
def projeto(): return [p for p in get('get-projects?team-id='+T) if p['name']=='QA'][0]['id']
def lote(): return max([f for f in get('get-project-files?project-id='+projeto()) if f['name'].startswith('QA s8 ') and f['name'].endswith(' '+os.getcwd().split('/')[-1])],key=lambda f:str(f.get('createdAt') or f['name']))['id']
def criar(nome): return post('create-file',projectId=projeto(),name=nome+' '+time.strftime('%H%M%S'),features=get('get-file?id='+lote())['features'])['id']
def publicar(lib,*usa):
    post('set-file-shared',id=lib,isShared=True)
    for f in usa: post('link-file-to-library',fileId=f,libraryId=lib)
def restaurar(f,rotulo):
    g.goto('about:blank'); s=[x for x in get('get-file-snapshots?file-id='+f) if x.get('label')==rotulo][0]; post('restore-file-snapshot',fileId=f,id=s['id'])
# aviso: None = nao procurar; 'ver' = so olhar; 'Update' ou 'Dismiss' = clicar se aparecer
def abrir(fid,aviso=None):
    g.goto('about:blank'); g.goto('http://localhost:9001/#/workspace?team-id='+T+'&file-id='+fid)
    m=g.get_by_text('MCP',exact=True).first; m.wait_for(timeout=40000); g.wait_for_timeout(1500)
    if aviso:
        u=g.get_by_role('button',name='Update' if aviso=='ver' else aviso,exact=True).first
        try: u.wait_for(timeout=9000); viu='sim'
        except Exception: viu='nao'
        if viu=='sim' and aviso!='ver': u.click(); g.wait_for_timeout(6000)
        say(viu)
    ok=g.get_by_text('MCP connected',exact=True); b=g.get_by_text('Connect',exact=True)
    for _ in range(8):
        m.click(); g.wait_for_timeout(900)
        if ok.count(): break
        if b.count(): b.first.click(timeout=4000); g.wait_for_timeout(2500)
        else: g.keyboard.press('Escape'); g.wait_for_timeout(1200)
    else: raise Exception('MCP nao conectou')
    g.keyboard.press('Escape'); g.wait_for_timeout(1500)
`;
const py=s=>PY+s;
const salvar=async()=>{await penpot.waitForSave(20000)};
const em=id=>{if(penpot.currentFile.id!==id) throw new Error('arquivo aberto errado: '+penpot.currentFile.name)};
const bib=async(q,id)=>{for(let i=0;i<40;i++){const l=penpot.library.connected.find(x=>x.id===id); if(l&&l.components.length) return l; await q.wt(400)} throw new Error('biblioteca não carregou')};
const comp=(l,id)=>l.components.find(c=>c.id===id);
const tela=(q,c)=>{const s=q.board({name:'Tela',fill:'#ffffff',flex:{gap:8,pad:10,align:'start'}}); const i=q.inst(c,s); q.rect({parent:s,name:'Depois'}); return {tela:s.id,copy:i.id}};
const depoisCerto=(q,c)=>{const s=q.s(c.tela),[i,d]=s.children; q.eq('irmão logo depois da cópia',d.x,i.x+i.width+8); q.eq('tela em volta',s.width,10+i.width+8+d.width+10)};
const cor=x=>[{fillColor:x,fillOpacity:1}];
const VERM='#cc0000',AZUL='#3366ff';
// esqueleto: montar(q) na biblioteca -> ids; usar(q,c,lib) no arquivo do lote; mexer(q,c) na biblioteca; volta com o aviso pedido
const caso=(id,title,hint,kind,o)=>({id:'S8-'+id,title,hint,kind,steps:[
 py(`f=lote(); l=criar('QA lib S8-${id}'); abrir(l); say(f+' '+l)`),
 async(q,ctx)=>{const [file,lib]=ctx.ui0.trim().split(/\s+/); em(lib); const p=await q.newPage('base'); const r=await o.montar(q); await q.sync(); await salvar(); return {file,lib,libPage:p.id,...r}},
 py(`publicar(CTX['lib'],CTX['file']); abrir(CTX['file'])`),
 async(q,c)=>{em(c.file); const l=await bib(q,c.lib); const p=await q.newPage(); const r=await o.usar(q,c,l); await q.sync(); await salvar(); return {page:p.id,...r}},
 ...(o.mexer?[
 py(`abrir(CTX['lib'])`),
 async(q,c)=>{em(c.lib); await q.open(c.libPage); const r=await o.mexer(q,c); await q.syncOff(); await salvar(); return r||{}},
 py(o.volta||`abrir(CTX['file'],${o.aviso===undefined?"'Update'":o.aviso?`'${o.aviso}'`:'None'})`)]:[]),
 ...(o.extra||[]),
 async(q,c)=>{em(c.file); await q.open(c.page); await q.settle(); await salvar(); return {}}],
 check:async(q,c)=>{await o.check(q,c); q.valid()}});
const botao=async(q)=>{const k=q.comp('Button',q.button({label:'Ok'})); return {comp:k.id,main:k.mainInstance().id}};
const usaBotao=async(q,c,l)=>tela(q,comp(l,c.comp));
const viu=(q,c,quer='sim')=>q.eq('aviso de atualização',c.ui6.trim(),quer);
// A usada dentro de um componente de B, usado em C (o arquivo do lote)
const tres=(id,title,hint,viaB)=>({id:'S8-'+id,title,hint,kind:'probe',steps:[
 py(`f=lote(); a=criar('QA lib S8-${id} A'); abrir(a); say(f+' '+a)`),
 async(q,ctx)=>{const [file,A]=ctx.ui0.trim().split(/\s+/); em(A); const p=await q.newPage('base'); const k=q.comp('Icon',q.board({name:'Icon',w:16,h:16,fill:AZUL})); await q.sync(); await salvar(); return {file,A,pA:p.id,icon:k.id,iconMain:k.mainInstance().id}},
 py(`b=criar('QA lib S8-${id} B'); publicar(CTX['A'],b); abrir(b); say(b)`),
 async(q,c)=>{const B=c.ui2.trim(); em(B); const a=await bib(q,c.A); const p=await q.newPage('base'); const b=q.board({name:'Button',flex:{gap:4,pad:8}}); q.inst(comp(a,c.icon),b); q.text('Ok',{parent:b}); const k=q.comp('Button',b); await q.sync(); await salvar(); return {B,pB:p.id,button:k.id}},
 py(`publicar(CTX['B'],CTX['file']); abrir(CTX['file'])`),
 async(q,c)=>{em(c.file); const l=await bib(q,c.B); const p=await q.newPage(); const t=tela(q,comp(l,c.button)); await q.sync(); await salvar(); return {page:p.id,...t}},
 py(`abrir(CTX['A'])`),
 async(q,c)=>{em(c.A); await q.open(c.pA); q.s(c.iconMain).fills=cor(VERM); await q.syncOff(); await salvar(); return {}},
 ...(viaB?[py(`abrir(CTX['B'],'Update')`),async(q,c)=>{em(c.B); await q.open(c.pB); await q.syncOff(); const x=q.find(q.L.components.find(k=>k.id===c.button).mainInstance(),'Icon'); await salvar(); return {corB:q.fill(x)}}]:[]),
 py(`abrir(CTX['file'],'Update')`),
 async(q,c)=>{em(c.file); await q.open(c.page); await q.settle(); await salvar(); return {}}],
 check:async(q,c)=>{const avisos=Object.keys(c).filter(k=>k.startsWith('ui')).sort((a,b)=>a.slice(2)-b.slice(2)); q.note('avisos (B, C)',avisos.slice(4).map(k=>c[k].trim())); if(viaB) q.eq('ícone dentro do Button em B',c.corB,VERM); q.eq('ícone dentro do Button em C',q.fill(q.find(c.copy,'Icon')),VERM); q.eq('sem override',q.touched(q.find(c.copy,'Icon').id),[]); depoisCerto(q,c); q.valid()}});

return [
caso('01','principal da biblioteca muda cor e padding; aceitar o aviso atualiza a cópia','controle','control',{montar:botao,usar:usaBotao,
 mexer:async(q,c)=>{const m=q.s(c.main); m.fills=cor(VERM); m.flex.leftPadding=40},
 check:async(q,c)=>{viu(q,c); q.eq('cor',q.fill(c.copy),VERM); q.eq('padding',q.pads(c.copy),[6,12,6,40]); q.eq('sem override',q.touched(c.copy),[]); depoisCerto(q,c)}}),
caso('02','rótulo cresce na biblioteca: a cópia e a tela do outro arquivo se refazem','upstream 13039, 13536 / auditoria 7','probe',{montar:botao,usar:async(q,c,l)=>{const t=await usaBotao(q,c,l); await q.settle(); return {...t,antes:q.s(t.copy).width}},
 mexer:async(q,c)=>{q.find(c.main,'Label').characters='Um rótulo bem mais comprido'; await q.sync(); return {larg:q.s(c.main).width}},
 check:async(q,c)=>{viu(q,c); q.eq('texto',q.find(c.copy,'Label').characters,'Um rótulo bem mais comprido'); q.eq('largura = principal',q.s(c.copy).width,c.larg,1); q.ok('cresceu',q.s(c.copy).width>c.antes+20,[c.antes,q.s(c.copy).width]); depoisCerto(q,c)}}),
caso('03','dispensar o aviso mantém a cópia como estava, mesmo depois de editar um componente local','upstream 9830','probe',{montar:botao,usar:async(q,c,l)=>{const t=await usaBotao(q,c,l); const k=q.comp('Local',q.button({name:'Local'})); const i=q.inst(k); return {...t,lm:k.mainInstance().id,li:i.id}},
 mexer:async(q,c)=>{q.s(c.main).fills=cor(VERM)},aviso:'Dismiss',
 extra:[async(q,c)=>{em(c.file); await q.open(c.page); const logo=q.fill(c.copy); q.s(c.lm).fills=cor('#00aa00'); await q.syncOff(); await salvar(); return {logo}}],
 check:async(q,c)=>{viu(q,c); q.eq('logo após dispensar',c.logo,AZUL); q.eq('depois de editar o componente local',q.fill(c.copy),AZUL); q.eq('cópia local atualizou',q.fill(c.li),'#00aa00')}}),
caso('04','cor da biblioteca muda junto com texto e tamanho da fonte: tudo chega','upstream 13910','probe',{
 montar:async q=>{const x=q.L.createColor(); x.name='Primaria'; x.color=AZUL; await q.wt(200); const b=q.button({label:'Ok'}); q.find(b,'Label').fills=[x.asFill()]; const k=q.comp('Button',b); return {comp:k.id,main:k.mainInstance().id,cor:x.id}},usar:usaBotao,
 mexer:async(q,c)=>{q.L.colors.find(x=>x.id===c.cor).color=VERM; await q.sync(); const l=q.find(c.main,'Label'); l.characters='Salvar agora'; l.fontSize='20'; await q.sync()},
 check:async(q,c)=>{viu(q,c); const l=q.find(c.copy,'Label'); q.eq('cor',q.fill(l),VERM); q.eq('texto',l.characters,'Salvar agora'); q.eq('fonte',l.fontSize,'20'); q.eq('sem override no texto',q.touched(l.id),[]); depoisCerto(q,c)}}),
caso('05','cor da biblioteca muda: a cópia muda e não fica marcada como override','auditoria 12 / upstream 13910','probe',{
 montar:async q=>{const x=q.L.createColor(); x.name='Primaria'; x.color=AZUL; await q.wt(200); const b=q.button({label:'Ok'}); b.fills=[x.asFill()]; const k=q.comp('Button',b); return {comp:k.id,main:k.mainInstance().id,cor:x.id}},usar:usaBotao,
 mexer:async(q,c)=>{q.L.colors.find(x=>x.id===c.cor).color=VERM},
 check:async(q,c)=>{viu(q,c); q.eq('cor',q.fill(c.copy),VERM); q.eq('continua ligada à cor da biblioteca',(q.s(c.copy).fills[0]||{}).fillColorRefId,c.cor); q.eq('sem override',q.touched(c.copy),[])}}),
caso('06','cor da biblioteca muda e, depois, o principal troca de cor: a segunda mudança também chega','auditoria 12','probe',{
 montar:async q=>{const x=q.L.createColor(); x.name='Primaria'; x.color=AZUL; await q.wt(200); const b=q.button({label:'Ok'}); b.fills=[x.asFill()]; const k=q.comp('Button',b); return {comp:k.id,main:k.mainInstance().id,cor:x.id}},usar:usaBotao,
 mexer:async(q,c)=>{q.L.colors.find(x=>x.id===c.cor).color=VERM},
 extra:[async(q,c)=>{em(c.file); await q.open(c.page); await q.settle(); await salvar(); return {meio:q.fill(c.copy)}},py(`abrir(CTX['lib'])`),async(q,c)=>{em(c.lib); await q.open(c.libPage); q.s(c.main).fills=cor('#00aa00'); await q.syncOff(); await salvar(); return {}},py(`abrir(CTX['file'],'Update')`)],
 check:async(q,c)=>{q.eq('primeira mudança',c.meio,VERM); q.eq('segunda mudança',q.fill(c.copy),'#00aa00'); q.eq('sem override',q.touched(c.copy),[])}}),
caso('07','valor de token da biblioteca muda com o arquivo fechado: aceitar o aviso atualiza a cópia','auditoria 15 / upstream 13886','probe',{
 montar:async q=>{await q.tok('color','c',AZUL); const r=await botao(q); await q.apply(r.main,'c',['fill']); return r},usar:usaBotao,
 mexer:async(q,c)=>{await q.setTok('c',VERM); return {corLib:q.fill(c.main)}},
 check:async(q,c)=>{q.eq('principal na biblioteca',c.corLib,VERM); viu(q,c); q.eq('cor',q.fill(c.copy),VERM); q.eq('nome do token',q.tk(c.copy,'fill'),q.T('c')); q.eq('sem override',q.touched(c.copy),[])}}),
caso('08','componente apagado na biblioteca: a cópia continua inteira e editável','-','probe',{montar:botao,usar:usaBotao,
 mexer:async(q,c)=>{q.L.components.find(k=>k.id===c.comp).remove()},aviso:'ver',
 extra:[async(q,c)=>{em(c.file); await q.open(c.page); q.find(c.copy,'Label').characters='Editado'; await q.sync(); await salvar(); return {}}],
 check:async(q,c)=>{q.eq('cor',q.fill(c.copy),AZUL); q.eq('texto editado',q.find(c.copy,'Label').characters,'Editado'); q.note('ainda é cópia',q.s(c.copy).isComponentCopyInstance()); depoisCerto(q,c)}}),
caso('09','cópia de variante da biblioteca: é reconhecida como variante, troca de estado e mantém o texto','auditoria 16','probe',{
 montar:async q=>{const v=await q.variants('Btn',['State'],[[['Default'],q.button({label:'Ok'})],[['Hover'],q.button({label:'Ok',fill:'#00aa00'})]]); return {comp:q.s(v.main.Default).component().id,main:v.main.Default}},
 usar:async(q,c,l)=>{const k=comp(l,c.comp)||l.components.find(x=>x.isVariant()).variants.variantComponents().find(x=>x.id===c.comp); const t=tela(q,k); await q.settle(); const ehVar=q.s(t.copy).isVariantHead(); q.find(t.copy,'Label').characters='Meu texto'; await q.settle(); q.s(t.copy).switchVariant(0,'Hover'); await q.sync(); return {tela:t.tela,copy:q.s(t.tela).children[0].id,ehVar}},
 check:async(q,c)=>{q.eq('isVariantHead na cópia de biblioteca',c.ehVar,true); q.eq('trocou',q.fill(c.copy),'#00aa00'); q.eq('texto mantido',q.find(c.copy,'Label').characters,'Meu texto'); depoisCerto(q,c)}}),
caso('10','texto trocado na cópia sobrevive à atualização da biblioteca','upstream 13036, 8266','probe',{montar:botao,usar:async(q,c,l)=>{const t=await usaBotao(q,c,l); await q.settle(); q.find(t.copy,'Label').characters='Meu texto'; return t},
 mexer:async(q,c)=>{q.s(c.main).fills=cor(VERM)},
 check:async(q,c)=>{viu(q,c); q.eq('cor',q.fill(c.copy),VERM); q.eq('texto',q.find(c.copy,'Label').characters,'Meu texto'); depoisCerto(q,c)}}),
caso('11','enviar mudança da cópia para o principal da biblioteca ("update main") altera a biblioteca','Figma push / auditoria -','probe',{montar:botao,usar:async(q,c,l)=>{const t=await usaBotao(q,c,l); const i=q.s(t.copy); i.fills=cor(VERM); await q.sync(); i.updateMain(); await q.syncOff(); return t},
 mexer:async(q,c)=>({corLib:q.fill(c.main)}),aviso:'ver',
 check:async(q,c)=>{q.eq('principal na biblioteca',c.corLib,VERM); q.eq('cópia',q.fill(c.copy),VERM); q.eq('cópia sem override',q.touched(c.copy),[])}}),
caso('12','restaurar versão antiga da biblioteca não solta as cópias','upstream 14031','probe',{montar:async q=>{const r=await botao(q); await q.sync(); await salvar(); await penpot.currentFile.saveVersion('v1'); return r},usar:usaBotao,
 mexer:async(q,c)=>{q.s(c.main).fills=cor(VERM)},
 volta:`restaurar(CTX['lib'],'v1'); abrir(CTX['file'],'Update')`,
 check:async(q,c)=>{const i=q.s(c.copy); q.eq('ainda é cópia',i.isComponentCopyInstance(),true); q.eq('componente encontrado',(i.component()||{}).id,c.comp); q.eq('cor da versão restaurada',q.fill(i),AZUL); q.note('aviso',c.ui6.trim())}}),
caso('13','biblioteca volta a uma versão sem o componente e depois à nova: a cópia religa','upstream 14031','probe',{montar:async q=>{await salvar(); await penpot.currentFile.saveVersion('v0'); const r=await botao(q); await q.sync(); await salvar(); await penpot.currentFile.saveVersion('v1'); return r},usar:usaBotao,
 mexer:async()=>{},volta:`restaurar(CTX['lib'],'v0'); abrir(CTX['file'],'Update')`,
 extra:[async(q,c)=>{em(c.file); await q.open(c.page); await q.settle(); await salvar(); return {meio:q.s(c.copy).isComponentCopyInstance()}},py(`restaurar(CTX['lib'],'v1'); abrir(CTX['file'],'Update')`)],
 check:async(q,c)=>{const i=q.s(c.copy); q.eq('cópia existe com a cor',i&&q.fill(i),AZUL); q.eq('era cópia enquanto o componente não existia',c.meio,true); q.eq('ainda é cópia',i.isComponentCopyInstance(),true); q.eq('componente encontrado',(i.component()||{}).id,c.comp)}}),
tres('14','bibliotecas em cadeia A → B → C: muda A, B aceita, C aceita','auditoria 20',true),
tres('15','bibliotecas em cadeia A → B → C: muda A e só C é aberto','auditoria 20',false),
// por ultimo: troca a fonte de tokens do arquivo do lote
caso('16','arquivo que usa os tokens da biblioteca: valor muda com o arquivo fechado e a peça local acompanha ao abrir','auditoria 15 / upstream 13886','probe',{
 montar:async q=>{await q.tok('color','c',AZUL); return botao(q)},
 usar:async(q,c,l)=>{penpot.library.tokensSource=l; await q.wt(1500); const s=q.set(); if(!s.active) s.toggleActive(); await q.wt(500); const b=q.board({name:'Peca'}); await q.apply(b,'c',['fill']); await q.settle(); return {b:b.id,antes:q.fill(b)}},
 mexer:async(q)=>{await q.setTok('c',VERM)},aviso:'Update',
 check:async(q,c)=>{q.eq('token aplicado antes',c.antes,AZUL); q.eq('token na peça',q.tk(c.b,'fill'),q.T('c')); q.eq('valor novo no arquivo',(q.t('c')||{}).resolvedValueString,VERM); q.eq('cor da peça',q.fill(c.b),VERM)}}),
];
})()
