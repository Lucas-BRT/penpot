(()=>{
// S5: troca de instancia (swapComponent) e padrao de slot
let N=0; const id=()=>'S5-'+String(++N).padStart(2,'0');
const cor=h=>[{fillColor:h,fillOpacity:1}];
const traco=(h,w)=>[{strokeColor:h,strokeOpacity:1,strokeStyle:'solid',strokeWidth:w,strokeAlignment:'inner'}];
const tenta=async f=>{try{await f(); return 'aceitou'}catch(e){return 'recusou: '+String((e&&e.message)||e).slice(0,160)}};
const cid=(q,x)=>{const c=q.s(x)&&q.s(x).component(); return c?c.id:null};
const CINZA='#888888',LARANJA='#ff8800';
// peca de troca: Forma (borda) + Label + Marca (cor propria de cada uma, prova a troca)
const peca=(q,n,marca,o={})=>{const b=q.board({name:n,w:o.w||80,h:o.h||24,fill:'#eeeeee',flex:o.solta?undefined:{gap:4,pad:4,h:'fix',v:'fix'}}); if(!o.solta) b.resize(o.w||80,o.h||24);
 const f=q.board({parent:b,name:'Forma',w:10,h:10,fill:'#222222',stroke:'#000000',sw:1}); if(!o.solta) q.text(o.txt||'Texto',{parent:b,name:'Label',fill:'#111111'}); q.rect({parent:b,name:'Marca',w:6,h:6,fill:marca});
 if(o.solta){f.x=b.x+2; f.y=b.y+2; const m=q.path(b,'Marca'); m.x=b.x+12; m.y=b.y+2} return q.comp(n,b)};
const AC=(q,o)=>[peca(q,'PecaA',CINZA,o),peca(q,'PecaC',LARANJA,o)];
const fila=(q,n,...cs)=>{const b=q.board({name:n,flex:{gap:8,pad:8}}); for(const c of cs){if(typeof c==='string') q.rect({parent:b,name:c}); else q.inst(c,b).name='Vaga'} return b};
const e=(q,x,c)=>{q.eq('componente trocado',cid(q,x),c.C); q.eq('desenho da nova peca',q.fill(q.path(x,'Marca')),LARANJA)};
const trocar=async(q,x,c)=>{q.s(x).swapComponent(c); await q.settle(1200)};
const simples=(title,hint,kind,step,check)=>({id:id(),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
// cena: Fila = X, Vaga(PecaA), Z; copia da Fila; n = vaga na copia
const cena=async(q,o={})=>{const p=await q.newPage(),[A,C]=AC(q); let H=q.comp('Fila',fila(q,'Fila','X',A,'Z')),p2; if(o.fora) p2=await q.newPage('uso'); const i=q.inst(H); await q.settle(); return {page:(p2||p).id,p:p.id,A:A.id,C:C.id,am:A.mainInstance().id,cm:C.mainInstance().id,H:H.mainInstance().id,copy:i.id,n:q.path(i,'Vaga').id,cx:C}};
const fim=x=>{const {cx,...r}=x; return r};
const ordem=(q,c)=>q.eq('lugar na fila',q.s(c.copy).children.map(x=>x.id).indexOf(c.n),1);
// caso padrao: override na peca (solta na pagina ou aninhada em copia), troca, override continua
const caso=(title,hint,o)=>['solta','aninhada'].filter(l=>!o.so||o.so===l).map(l=>({id:id(),title:title+' ('+l+')',hint,kind:o.kind||'probe',
 steps:[async q=>{const p=await q.newPage(); if(o.antes) await o.antes(q); const [A,C]=AC(q); if(o.main) for(const c of [A,C]) await o.main(q,c.mainInstance()); let copy,n; if(l==='solta'){copy=n=q.inst(A).id}else{const i=q.inst(q.comp('Fila',fila(q,'Fila','X',A,'Z'))); await q.settle(); copy=i.id; n=q.path(i,'Vaga').id}
  await q.settle(); const al=()=>o.alvo?q.path(n,o.alvo):q.s(n); await o.over(q,al()); await q.settle(); const antes=o.get(q,al()); await trocar(q,n,C); return {page:p.id,copy,n,C:C.id,antes}}],
 check:async(q,c)=>{const x=o.alvo?q.path(c.n,o.alvo):q.s(c.n); q.eq('override existia antes da troca',c.antes,o.want); e(q,c.n,c); q.eq('override mantido',o.get(q,x),o.want); if(o.mais) o.mais(q,c,x); q.note('marcas',q.touched(x.id)); q.valid()}}));
const daUI="g.get_by_test_id('right-sidebar').get_by_test_id('component-pill-button').click(); g.wait_for_timeout(1000); g.get_by_test_id('right-sidebar').get_by_title(CTX['nome'], exact=True).last.click(); g.wait_for_timeout(2500)";
// slots
const slot=q=>{const b=q.board({name:'Slot',w:120,h:40,fill:'#f5f5f5',stroke:'#999999',sw:1}); return q.comp('Slot',b)};
const cartao=(q,n,S,o={})=>{const b=q.board({name:n,flex:{dir:'column',gap:8,pad:8,h:'fix'}}); b.resize(o.w||240,60); b.flex.verticalSizing='auto'; q.text(n,{parent:b,name:'Titulo'}); const s=q.inst(S,b); s.name='Vaga'; q.item(s,{h:'fill'}); q.rect({parent:b,name:'Rodape',h:10}); return q.comp(n,b)};
const conteudo=(q,n,c,S)=>{const b=q.board({name:n,w:120,h:30,fill:c,flex:{dir:'column',gap:4,pad:4,h:'fix'}}); q.text(n,{parent:b,name:'Dentro'}); if(S){const s=q.inst(S,b); s.name='Vaga'} return q.comp(n,b)};
const cenaSlot=async q=>{const p=await q.newPage(),S=slot(q),K=cartao(q,'Cartao',S),U=conteudo(q,'Lista','#ccffcc'),W=conteudo(q,'Aviso','#ffcccc'),i=q.inst(K); await q.settle(); return {p,S,K,U,W,i,ctx:{page:p.id,S:S.id,U:U.id,W:W.id,um:U.mainInstance().id,K:K.mainInstance().id,copy:i.id,n:q.path(i,'Vaga').id}}};
const noLugar=(q,c)=>{q.eq('ordem no cartao',q.s(c.copy).children.map(x=>x.id).indexOf(c.n),1); q.eq('largura preenche',q.size(c.n)[0],224); const lc=q.s(c.n).layoutChild; q.note('sizing',lc&&lc.horizontalSizing)};

return [
// ---- overrides que devem sobreviver a troca
...caso('texto trocado fica depois do swap','upstream 13036',{alvo:'Label',over:(q,s)=>{s.characters='Comprar'},get:(q,s)=>s.characters,want:'Comprar'}),
...caso('cor do texto fica depois do swap','auditoria 3',{alvo:'Label',over:(q,s)=>{s.fills=cor('#ff0000')},get:(q,s)=>q.fill(s),want:'#ff0000'}),
...caso('token de borda do icone fica depois do swap','upstream 13884',{alvo:'Forma',antes:q=>q.tok('color','c','#ff0000'),over:(q,s)=>q.apply(s,'c',['strokeColor']),get:(q,s)=>q.stroke(s)[0],want:'#ff0000',mais:(q,c,x)=>q.eq('token',q.tk(x,'strokeColor'),q.T('c'))}),
...caso('token de contexto sobre icone que ja tem token','upstream 13884 (receita)',{so:'aninhada',alvo:'Forma',antes:async q=>{await q.tok('color','icone','#222222'); await q.tok('color','texto','#ff0000')},main:(q,m)=>q.apply(q.path(m,'Forma'),'icone',['fill']),over:(q,s)=>q.apply(s,'texto',['fill']),get:(q,s)=>q.fill(s),want:'#ff0000',mais:(q,c,x)=>q.eq('token do contexto',q.tk(x,'fill'),q.T('texto'))}),
...caso('peca escondida continua escondida depois do swap','upstream 13884, 13885',{over:(q,s)=>{s.hidden=true},get:(q,s)=>s.hidden,want:true}),
...caso('camada interna escondida continua escondida','upstream 13884',{so:'aninhada',alvo:'Forma',over:(q,s)=>{s.hidden=true},get:(q,s)=>s.hidden,want:true}),
...caso('nome de camada dado na copia fica depois do swap','-',{so:'aninhada',over:(q,s)=>{s.name='Meu icone'},get:(q,s)=>s.name,want:'Meu icone'}),
...caso('tamanho dado na copia fica depois do swap','-',{so:'aninhada',over:(q,s)=>s.resize(120,30),get:(q,s)=>q.size(s),want:[120,30]}),
...caso('margem dada na copia fica depois do swap','controle (swap-keep-attrs)',{so:'aninhada',kind:'control',over:(q,s)=>{q.item(s,{leftMargin:10})},get:(q,s)=>s.layoutChild.leftMargin,want:10}),
// ---- pela interface
...[['token de contexto','upstream 13884 (interface)',async(q,n)=>{await q.tok('color','texto','#ff0000'); await q.apply(q.path(n,'Forma'),'texto',['fill'])},(q,c)=>{q.eq('token',q.tk(q.path(c.n,'Forma'),'fill'),q.T('texto'))}],['peca escondida','upstream 13885 (interface)',async(q,n)=>{q.s(n).hidden=true},(q,c)=>q.eq('escondida',q.s(c.n).hidden,true)]].map(([t,h,f,ver])=>simples('trocar pelo painel: '+t,h,'probe',
 [async q=>{const x=await cena(q),nome='Peca '+q.ID; x.cx.name=nome; await f(q,x.n); await q.settle(); penpot.selection=[q.s(x.n)]; await q.wt(800); return {...fim(x),nome}},daUI],
 async(q,c)=>{e(q,c.n,c); ver(q,c); ordem(q,c); q.valid()})),
// ---- lugar e medidas
simples('controle: troca na copia mantem o lugar e o id','upstream 13409','control',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); return fim(x)},
 async(q,c)=>{q.ok('id mantido',q.s(c.n)); e(q,c.n,c); ordem(q,c); q.eq('principal intacto',cid(q,q.s(c.H).children[1]),c.A); q.valid()}),
simples('controle: troca no principal chega nas copias','controle','control',
 async q=>{const x=await cena(q); await trocar(q,q.path(x.H,'Vaga').id,x.cx); await q.sync(); return fim(x)},
 async(q,c)=>{e(q,q.s(c.copy).children[1],c); q.eq('3 filhos',q.s(c.copy).children.length,3); q.valid()}),
simples('troca no principal chega em copia de outra pagina','cascata','probe',
 async q=>{const x=await cena(q,{fora:1}); await q.open(x.p); await trocar(q,q.path(x.H,'Vaga').id,x.cx); await q.syncOff(); return fim(x)},
 async(q,c)=>{e(q,q.s(c.copy).children[1],c); q.valid()}),
simples('peca em "preencher" continua preenchendo','swap-keep-attrs','probe',
 async q=>{const x=await cena(q); q.s(x.copy).resize(500,40); await q.settle(); q.item(q.s(x.n),{h:'fill'}); await q.settle(); const larg=q.s(x.n).width; await trocar(q,x.n,x.cx); return {...fim(x),larg}},
 async(q,c)=>{e(q,c.n,c); q.eq('modo',q.s(c.n).layoutChild.horizontalSizing,'fill'); q.ok('estava larga',c.larg>200,c.larg); q.eq('largura',q.s(c.n).width,c.larg); q.valid()}),
...[['dadas na copia','right','bottom',true],['scale/scale vindas do principal','scale','scale',false]].map(([t,h,v,naCopia])=>simples('restricoes '+t+' ficam depois do swap','upstream 13930','probe',
 async q=>{const p=await q.newPage(),[A,C]=AC(q,{solta:1}),b=q.board({name:'Suporte',w:200,h:100}),a=q.inst(A,b); a.name='Vaga'; a.x=b.x+20; a.y=b.y+30; const poe=s=>{s.constraintsHorizontal=h; s.constraintsVertical=v}; if(!naCopia) poe(a); const H=q.comp('Suporte',b),i=q.inst(H); await q.settle(); const onde=naCopia?q.path(i,'Vaga'):q.path(H.mainInstance(),'Vaga'); if(naCopia){poe(onde); await q.settle()} await trocar(q,onde.id,C); await q.sync(); return {page:p.id,C:C.id,n:onde.id,H:H.mainInstance().id,copy:i.id}},
 async(q,c)=>{const x=naCopia?[c.n]:[c.n,q.s(c.copy).children[0].id]; for(const y of x){e(q,y,c); q.eq('restricoes',[q.s(y).constraintsHorizontal,q.s(y).constraintsVertical],[h,v])} q.valid()})),
simples('peca trocada fica dentro do pai (icone em quadro sem layout, 2 niveis)','upstream 13003','probe',
 async q=>{const p=await q.newPage(),[A,C]=AC(q,{solta:1,w:16,h:16}),w=q.board({name:'Moldura',w:24,h:24}),a=q.inst(A,w); a.name='Vaga'; a.x=w.x+4; a.y=w.y+4; const M=q.comp('Moldura',w),b=q.board({name:'Campo',flex:{gap:8,pad:8}}); q.text('Nome',{parent:b}); q.inst(M,b).name='Moldura'; const i=q.inst(q.comp('Campo',b),null,{x:1700,y:900}); await q.settle(); const n=q.path(i,'Moldura','Vaga'); const antes=[n.parentX,n.parentY]; await trocar(q,n.id,C); return {page:p.id,C:C.id,n:n.id,copy:i.id,antes}},
 async(q,c)=>{const s=q.s(c.n); e(q,c.n,c); q.eq('posicao no pai antes',c.antes,[4,4]); q.eq('posicao no pai depois',[Math.round(s.parentX),Math.round(s.parentY)],[4,4]); q.eq('tamanho',q.size(s),[16,16]); q.valid()}),
simples('peca de outro tamanho faz o pai justo crescer','-','probe',
 async q=>{const p=await q.newPage(),A=peca(q,'PecaA',CINZA),C=peca(q,'PecaC',LARANJA,{w:140,h:50}),i=q.inst(q.comp('Fila',fila(q,'Fila','X',A,'Z'))); await q.settle(); const n=q.path(i,'Vaga').id; await trocar(q,n,C); return {page:p.id,C:C.id,copy:i.id,n}},
 async(q,c)=>{e(q,c.n,c); q.eq('peca',q.size(c.n),[140,50]); q.eq('fila',q.size(c.copy),[212,66]); q.valid()}),
simples('troca dentro de um pai em grade mantem a celula','component-swap / grade','probe',
 async q=>{const p=await q.newPage(),[A,C]=AC(q),b=q.board({name:'Grade',w:300,h:120}),g=b.addGridLayout(); g.addColumn('flex',1); g.addColumn('flex',1); g.addRow('flex',1); g.addRow('flex',1); const r=q.rect({name:'X'}); g.appendChild(r,1,1); const a=A.instance(); g.appendChild(a,1,2); a.name='Vaga'; const i=q.inst(q.comp('Grade',b)); await q.settle(); const n=q.path(i,'Vaga'),cel=s=>[s.layoutCell.row,s.layoutCell.column],antes=cel(n); await trocar(q,n.id,C); return {page:p.id,C:C.id,copy:i.id,n:n.id,antes}},
 async(q,c)=>{const l=q.s(c.n).layoutCell; e(q,c.n,c); q.ok('tinha celula',c.antes[0]&&c.antes[1],c.antes); q.eq('celula depois',[l.row,l.column],c.antes); q.valid()}),
// ---- editar principais depois da troca
...[['na mesma pagina',0],['em outra pagina',1]].map(([t,fora])=>simples('mudar o principal da peca colocada chega na copia, '+t,'cascata',fora?'probe':'control',
 async q=>{const x=await cena(q,{fora}); await trocar(q,x.n,x.cx); if(fora) await q.open(x.p); q.path(x.cm,'Forma').fills=cor('#00ff00'); await(fora?q.syncOff():q.sync()); return fim(x)},
 async(q,c)=>{e(q,c.n,c); q.eq('cor nova',q.fill(q.path(c.n,'Forma')),'#00ff00'); q.valid()})),
simples('controle: mudar o principal da peca antiga nao mexe na trocada','cascata','control',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); q.path(x.am,'Forma').fills=cor('#00ff00'); await q.sync(); return fim(x)},
 async(q,c)=>{e(q,c.n,c); q.eq('cor',q.fill(q.path(c.n,'Forma')),'#222222'); q.valid()}),
simples('controle: mudar o principal hospedeiro chega e a troca fica','cascata','control',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); q.s(x.H).fills=cor('#ffee00'); q.path(x.H,'X').fills=cor('#0000ff'); await q.sync(); return fim(x)},
 async(q,c)=>{e(q,c.n,c); ordem(q,c); q.eq('fila e X',[q.fill(c.copy),q.fill(q.path(c.copy,'X'))],['#ffee00','#0000ff']); q.valid()}),
simples('reordenar a vaga no principal: copia segue e a troca fica','upstream 13917 (vizinho)','probe',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); q.s(x.H).insertChild(0,q.path(x.H,'Vaga')); await q.sync(); return fim(x)},
 async(q,c)=>{q.eq('principal',q.kids(c.H),['Vaga','X','Z']); e(q,q.s(c.copy).children[0],c); q.eq('3 filhos',q.s(c.copy).children.length,3); q.valid()}),
simples('mudar outra camada de lugar no principal mantem a troca','upstream 13917 (controle)','control',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); const b=q.board({parent:q.s(x.H),name:'Quadro',w:40,h:40}); b.appendChild(q.path(x.H,'Z')); await q.sync(); return fim(x)},
 async(q,c)=>{e(q,c.n,c); ordem(q,c); q.ok('Z no quadro',q.path(c.copy,'Quadro','Z')); q.valid()}),
simples('apagar a vaga no principal remove a peca trocada da copia','upstream 13246','probe',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); q.path(x.H,'Vaga').remove(); await q.sync(); return fim(x)},
 async(q,c)=>{q.eq('principal',q.kids(c.H),['X','Z']); q.eq('copia',q.kids(c.copy),['X','Z']); q.valid()}),
simples('principal troca a vaga depois da copia: copia fica com a dela','-','probe',
 async q=>{const x=await cena(q),D=peca(q,'PecaD','#00aaaa'); await trocar(q,x.n,x.cx); await trocar(q,q.path(x.H,'Vaga').id,D); await q.sync(); return {...fim(x),D:D.id}},
 async(q,c)=>{q.eq('principal com D',cid(q,q.s(c.H).children[1]),c.D); e(q,q.s(c.copy).children[1],c); q.eq('3 filhos',q.s(c.copy).children.length,3); q.valid()}),
simples('apagar o componente da peca colocada nao apaga a peca da copia','-','probe',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); x.cx.remove(); await q.sync(); return fim(x)},
 async(q,c)=>{ordem(q,c); q.eq('desenho continua',q.fill(q.path(c.n,'Marca')),LARANJA); q.valid()}),
// ---- niveis intermediarios
...[['antes de existir a copia de fora',0],['depois de existir a copia de fora',1]].map(([t,dep])=>simples('troca num nivel do meio, '+t,'cascata por niveis','probe',
 async q=>{const x=await cena(q),t=q.board({name:'Tela',flex:{dir:'column',gap:8,pad:8}}); q.inst(q.s(x.H).component(),t).name='Fila'; const T=q.comp('Tela',t); let o=dep&&q.inst(T); await q.settle(); await trocar(q,q.path(t,'Fila','Vaga').id,x.cx); await q.sync(); if(!dep){o=q.inst(T); await q.settle()} return {...fim(x),o:o.id,t:t.id}},
 async(q,c)=>{const v=q.s(c.o).children[0].children; q.eq('fila de fora com 3',v.length,3); e(q,v[1],c); q.eq('fila original intacta',cid(q,q.s(c.H).children[1]),c.A); q.eq('copia simples da fila intacta',cid(q,c.n),c.A); q.valid()})),
simples('troca no meio e outra troca fora: vale a de fora, mesmo se o meio mudar','cascata por niveis','probe',
 async q=>{const x=await cena(q),D=peca(q,'PecaD','#00aaaa'),t=q.board({name:'Tela',flex:{gap:8,pad:8}}); q.inst(q.s(x.H).component(),t).name='Fila'; const T=q.comp('Tela',t); await trocar(q,q.path(t,'Fila','Vaga').id,D); const o=q.inst(T); await q.settle(); await trocar(q,o.children[0].children[1].id,x.cx); await trocar(q,t.children[0].children[1].id,q.s(x.am).component()); await q.sync(); return {...fim(x),o:o.id,t:t.id}},
 async(q,c)=>{q.eq('meio voltou para A',cid(q,q.s(c.t).children[0].children[1]),c.A); const v=q.s(c.o).children[0].children; q.eq('3 filhos',v.length,3); e(q,v[1],c); q.valid()}),
simples('mudar a base da peca trocada no meio chega na copia de fora','cascata por niveis','control',
 async q=>{const x=await cena(q),t=q.board({name:'Tela',flex:{gap:8,pad:8}}); q.inst(q.s(x.H).component(),t).name='Fila'; const T=q.comp('Tela',t); await trocar(q,q.path(t,'Fila','Vaga').id,x.cx); const o=q.inst(T); await q.settle(); q.path(x.cm,'Forma').fills=cor('#00ff00'); await q.sync(); return {...fim(x),o:o.id}},
 async(q,c)=>{const v=q.s(c.o).children[0].children[1]; e(q,v,c); q.eq('cor nova',q.fill(q.path(v,'Forma')),'#00ff00'); q.valid()}),
// ---- variantes e volta
simples('trocar por componente com variantes e depois mudar a variante mantem o texto','upstream 12284, 13933','probe',
 async q=>{const x=await cena(q); const f=m=>{const b=q.board({name:'Selo',flex:{gap:4,pad:4}}); q.text('Texto',{parent:b,name:'Label',fill:'#111111'}); q.rect({parent:b,name:'Marca',fill:m}); return b}; const v=await q.variants('Selo',['Estado'],[[['A'],f(CINZA)],[['B'],f(LARANJA)]]); q.path(x.n,'Label').characters='Comprar'; await q.settle(); await trocar(q,x.n,q.s(v.main.A).component()); const meio=q.path(x.n,'Label').characters; q.s(x.n).switchVariant(0,'B'); await q.settle(1200); return {...fim(x),v,meio}},
 async(q,c)=>{q.eq('variante B',cid(q,c.n),cid(q,c.v.main.B)); q.eq('texto depois do swap',c.meio,'Comprar'); q.eq('texto depois da variante',q.path(c.n,'Label').characters,'Comprar'); ordem(q,c); q.valid()}),
simples('trocar e voltar: a peca original volta a herdar','-','probe',
 async q=>{const x=await cena(q),A=q.s(x.am).component(); await trocar(q,x.n,x.cx); await trocar(q,x.n,A); q.path(x.am,'Forma').fills=cor('#00ff00'); await q.sync(); return fim(x)},
 async(q,c)=>{q.eq('voltou a A',cid(q,c.n),c.A); ordem(q,c); q.eq('herda',q.fill(q.path(c.n,'Forma')),'#00ff00'); q.note('marcas',q.touched(c.n)); q.valid()}),
...[['na peca trocada','n'],['na copia inteira','copy']].map(([t,k])=>simples('restaurar overrides '+t+' desfaz a troca sem sumir com a peca','armadilha resetOverrides','probe',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); q.s(x[k]).resetOverrides(); await q.sync(); return fim(x)},
 async(q,c)=>{const f=q.s(c.copy).children; q.eq('3 filhos',f.length,3); q.eq('vaga original de volta',f[1]&&cid(q,f[1]),c.A); q.valid()})),
simples('controle: duplicar a copia leva a troca junto','-','control',
 async q=>{const x=await cena(q); await trocar(q,x.n,x.cx); const d=q.s(x.copy).clone(); await q.settle(); d.y=300; await q.settle(); return {...fim(x),d:d.id}},
 async(q,c)=>{e(q,q.s(c.d).children[1],c); q.eq('duplicata ligada',cid(q,c.d),cid(q,c.H)); q.valid()}),
// ---- slots
simples('controle: slot trocado na copia preenche e fica no lugar','slot','control',
 async q=>{const x=await cenaSlot(q); await trocar(q,x.ctx.n,x.U); return x.ctx},
 async(q,c)=>{q.eq('conteudo',cid(q,c.n),c.U); noLugar(q,c); q.eq('principal continua com Slot',cid(q,q.s(c.K).children[1]),c.S); q.valid()}),
simples('controle: slot trocado no principal chega na copia preenchendo','slot','control',
 async q=>{const x=await cenaSlot(q); await trocar(q,q.path(x.ctx.K,'Vaga').id,x.U); await q.sync(); return x.ctx},
 async(q,c)=>{const n=q.s(c.copy).children[1]; q.eq('conteudo',cid(q,n),c.U); q.eq('largura',q.size(n)[0],224); q.valid()}),
simples('conteudo do slot cresce no principal: o cartao cresce junto','slot / reflow','probe',
 async q=>{const x=await cenaSlot(q); await trocar(q,x.ctx.n,x.U); const h=q.s(x.ctx.copy).height; q.rect({parent:q.s(x.ctx.um),name:'Mais',h:50}); await q.sync(); return {...x.ctx,h,cresceu:q.s(x.ctx.um).height}},
 async(q,c)=>{q.ok('linha nova na copia',q.path(c.n,'Mais')); q.eq('altura da peca igual ao principal',q.s(c.n).height,q.s(c.um).height); q.eq('altura do cartao',q.s(c.copy).height,c.h+54); noLugar(q,c); q.valid()}),
simples('slots dentro de slots, 3 niveis','slot 3 niveis','probe',
 async q=>{const x=await cenaSlot(q),L2=conteudo(q,'Nivel2','#ddddff',x.S),L3=conteudo(q,'Nivel3','#ffddff',x.S); const v=s=>s.children.find(y=>y.isComponentHead()); await trocar(q,x.ctx.n,L2); const a=v(q.s(x.ctx.n)).id; await trocar(q,a,L3); const b=v(q.s(a)).id; await trocar(q,b,x.U); x.U.mainInstance().fills=cor('#00ff00'); await q.sync(); return {...x.ctx,L2:L2.id,L3:L3.id,a,b}},
 async(q,c)=>{q.eq('cadeia',[c.n,c.a,c.b].map(y=>cid(q,y)),[c.L2,c.L3,c.U]); q.eq('um dentro do outro',[q.s(c.a).parent.id,q.s(c.b).parent.id],[c.n,c.a]); q.eq('base muda no fundo',q.fill(c.b),'#00ff00'); noLugar(q,c); q.valid()}),
simples('3 niveis: mudar o cartao de fora mantem os slots de dentro','slot 3 niveis','probe',
 async q=>{const x=await cenaSlot(q),L2=conteudo(q,'Nivel2','#ddddff',x.S); await trocar(q,x.ctx.n,L2); const a=q.s(x.ctx.n).children.find(y=>y.isComponentHead()).id; await trocar(q,a,x.U); q.path(x.ctx.K,'Titulo').characters='Novo titulo'; q.s(x.ctx.K).flex.rowGap=20; await q.sync(); return {...x.ctx,L2:L2.id,a}},
 async(q,c)=>{q.eq('titulo e gap',[q.path(c.copy,'Titulo').characters,q.gaps(c.copy)[0]],['Novo titulo',20]); q.eq('cadeia',[c.n,c.a].map(y=>cid(q,y)),[c.L2,c.U]); noLugar(q,c); q.valid()}),
simples('slot trocado por outra variante do proprio hospedeiro fica no lugar','armadilha: mesmo tipo do hospedeiro','probe',
 async q=>{const p=await q.newPage(),S=slot(q),f=()=>fila(q,'Linha','X',S,'Z'),v=await q.variants('Linha',['Tam'],[[['P'],f()],[['G'],fila(q,'Linha','X','Z')]]),i=q.inst(q.s(v.main.P).component()); await q.settle(); const n=q.path(i,'Vaga').id; await trocar(q,n,q.s(v.main.G).component()); return {page:p.id,copy:i.id,n,v}},
 async(q,c)=>{q.eq('conteudo',cid(q,c.n),cid(q,c.v.main.G)); ordem(q,c); q.valid()}),
simples('slot trocado pelo mesmo componente do hospedeiro: recusa ou fica no lugar','armadilha: Row em Row','probe',
 async q=>{const p=await q.newPage(),S=slot(q),H=q.comp('Linha',fila(q,'Linha','X',S,'Z')),i=q.inst(H); await q.settle(); const n=q.path(i,'Vaga').id,r=await tenta(()=>q.s(n).swapComponent(H)); await q.settle(1200); return {page:p.id,copy:i.id,n,r,S:S.id,H:H.id}},
 async(q,c)=>{q.note('resposta',c.r); ordem(q,c); q.eq('3 filhos',q.s(c.copy).children.length,3); q.eq('componente coerente com a resposta',cid(q,c.n),c.r==='aceitou'?c.H:c.S); q.valid()}),
// ---- recusas
simples('controle: trocar por algo que nao e componente avisa','-','control',
 async q=>{const x=await cena(q),r=await tenta(()=>q.s(x.n).swapComponent(q.s(x.cm))); return {...fim(x),r}},
 async(q,c)=>{q.ok('erro claro',c.r.startsWith('recusou'),c.r); q.eq('nada mudou',cid(q,c.n),c.A); q.valid()}),
];
})()
