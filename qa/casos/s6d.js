(()=>{
// S6D (podem corromper o arquivo, rodar separado): gravacoes recusadas, referencias quebradas
let N=0; const id=()=>'S6D-'+String(++N).padStart(2,'0');
const cor=h=>[{fillColor:h,fillOpacity:1}];
const tenta=async f=>{try{const r=await f(); return r===null?'nulo':'aceitou'}catch(e){return 'recusou: '+String((e&&e.message)||e).slice(0,160)}};
const P=(q,m,...n)=>q.path(m,...n);
const cid=(q,x)=>{const c=q.s(x)&&q.s(x).component(); return c?c.id:null};
const arv=(q,x)=>(q.s(x).children||[]).map(function f(s){const k=s.children||[]; return k.length?[s.name,k.map(f)]:s.name});
const peca=(q,n,c)=>{const b=q.board({name:n,w:20,h:20,fill:null}); q.rect({parent:b,name:'Forma',w:10,h:10,fill:c}); return q.comp(n,b)};
const fila=(q,A)=>{const b=q.board({name:'Fila',flex:{gap:8,pad:8}}); q.rect({parent:b,name:'X',w:30,h:12}); q.inst(A,b).name='Vaga'; q.rect({parent:b,name:'Z',w:14,h:40}); return b};
const simples=(title,hint,kind,step,check)=>({id:id(),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
const achaC=(q,x,k)=>{const i=q.s(x).id,r=[]; q.walk(q.s(x),s=>{if(s.id!==i&&s.isComponentHead()&&cid(q,s)===k) r.push(s)}); return r};
// Fila com Vaga trocada por C: na copia (onde='copia') ou no principal do meio (onde='meio', copia da Tela)
const cena=async(q,onde='copia')=>{const p=await q.newPage(),A=peca(q,'PecaA','#888888'),C=peca(q,'PecaC','#ff8800'),H=q.comp('Fila',fila(q,A)); let alvo,t=null;
 if(onde==='meio'){t=q.board({name:'Tela',flex:{gap:8,pad:8}}); q.inst(H,t).name='Fila'; const T=q.comp('Tela',t); await q.settle(); P(q,t,'Fila','Vaga').swapComponent(C); await q.settle(1000); const o=q.inst(T); await q.settle(); alvo=P(q,o,'Fila').id}
 else{const i=q.inst(H); await q.settle(); alvo=i.id; if(onde==='copia'){P(q,i,'Vaga').swapComponent(C); await q.settle(1000)}}
 return {page:p.id,A:A.id,C:C.id,am:A.mainInstance().id,H:H.mainInstance().id,alvo,t:t&&t.id}};
const OPS=[
 ['mover a vaga para um quadro novo',(q,m)=>{const b=q.board({parent:m,name:'Quadro',w:40,h:40}); b.appendChild(P(q,m,'Vaga'))},'Quadro'],
 ['agrupar a vaga',(q,m)=>{penpot.group([P(q,m,'X'),P(q,m,'Vaga')]).name='Quadro'},'Quadro'],
 ['envolver a vaga em quadro flex',(q,m)=>{const b=q.board({parent:m,name:'Quadro',flex:{gap:4}}); b.appendChild(P(q,m,'Vaga')); b.appendChild(P(q,m,'X'))},'Quadro'],
];
return [
...OPS.flatMap(([t,f,n])=>['copia','meio'].map(o=>simples(t+' no principal, vaga trocada '+(o==='copia'?'na copia':'num nivel do meio'),'upstream 13917, 13698','probe',
 async q=>{const x=await cena(q,o); f(q,q.s(x.H)); await q.sync(); return x},
 async(q,c)=>{q.ok('principal mudou',P(q,c.H,n,'Vaga'),arv(q,c.H)); q.ok('copia tem o quadro novo',P(q,c.alvo,n),arv(q,c.alvo)); const y=achaC(q,c.alvo,c.C); q.eq('a troca continua, uma vez',y.length,1); q.eq('dentro do quadro novo',y[0]&&y[0].parent.name,n); q.eq('sem a peca antiga sobrando',achaC(q,c.alvo,c.A).length,0); q.valid()}))),
simples('levar para um quadro a peca ja trocada no proprio principal do meio','upstream 13698 (relocate de copia trocada)','probe',
 async q=>{const p=await q.newPage(),A=peca(q,'PecaA','#888888'),C=peca(q,'PecaC','#ff8800'),H=q.comp('Fila',fila(q,A)),i=q.inst(H); await q.settle(); P(q,H.mainInstance(),'Vaga').swapComponent(C); await q.sync(); const m=H.mainInstance(),b=q.board({parent:m,name:'Quadro',w:40,h:40}); b.appendChild(achaC(q,m,C.id)[0]); await q.sync(); return {page:p.id,A:A.id,C:C.id,H:m.id,alvo:i.id}},
 async(q,c)=>{q.eq('estrutura igual',arv(q,c.alvo),arv(q,c.H)); q.eq('peca C dentro do quadro',achaC(q,c.alvo,c.C).map(s=>s.parent.name),['Quadro']); q.valid()}),
simples('apagar na base a vaga que foi trocada num nivel do meio','upstream 13246','probe',
 async q=>{const x=await cena(q,'meio'); P(q,x.H,'Vaga').remove(); await q.sync(); return x},
 async(q,c)=>{q.eq('base',q.kids(c.H),['X','Z']); q.eq('meio e copia de fora',[P(q,c.t,'Fila'),c.alvo].map(m=>q.kids(m)),[['X','Z'],['X','Z']]); q.valid()}),
simples('desligar no principal a peca que a copia trocou','upstream 13246 (ref-shape-is-not-head)','probe',
 async q=>{const x=await cena(q); P(q,x.H,'Vaga').detach(); await q.sync(); return x},
 async(q,c)=>{q.eq('3 filhos',q.s(c.alvo).children.length,3); q.eq('troca da copia continua',achaC(q,c.alvo,c.C).length,1); q.valid()}),
simples('mudar a estrutura do principal e sair da pagina na hora: copias em outra pagina nao ficam quebradas','upstream 13246, 13700 / sync cancelado','probe',
 async q=>{const p=await q.newPage(),A=peca(q,'PecaA','#888888'),H=q.comp('Fila',fila(q,A)),p2=await q.newPage('uso'),i=q.inst(H); await q.settle(); await q.open(p); const p3=await q.newPage('vazia'); await q.open(p); P(q,H.mainInstance(),'X').remove(); P(q,H.mainInstance(),'Vaga').detach(); await q.open(p3); await q.syncOff(); return {page:p2.id,H:H.mainInstance().id,alvo:i.id}},
 async(q,c)=>{q.eq('copia igual ao principal',arv(q,c.alvo),arv(q,c.H)); q.eq('vaga desligada nas duas',[c.H,c.alvo].map(m=>P(q,m,'Vaga').isComponentHead()),[false,false]); q.valid()}),
// ---- flex vira grade
...[['mesma pagina',0],['outra pagina',1]].map(([t,fora])=>simples('principal passa de flex para grade, copia em '+t,'upstream 11417','probe',
 async q=>{const p=await q.newPage(),A=peca(q,'PecaA','#888888'),H=q.comp('Fila',fila(q,A)),p2=fora?await q.newPage('uso'):null,i=q.inst(H); await q.settle(); if(fora) await q.open(p); const m=H.mainInstance(); m.addGridLayout(); await(fora?q.syncOff():q.sync()); return {page:(p2||p).id,H:m.id,alvo:i.id}},
 async(q,c)=>{const nomes=x=>q.s(x).children.map(s=>[s.name,s.layoutCell&&s.layoutCell.row,s.layoutCell&&s.layoutCell.column]); q.ok('principal e grade',q.s(c.H).grid); q.ok('copia e grade',q.s(c.alvo).grid); q.eq('ordem e celulas iguais',nomes(c.alvo),nomes(c.H)); q.eq('tamanhos iguais',q.s(c.alvo).children.map(s=>q.size(s)),q.s(c.H).children.map(s=>q.size(s))); q.valid()})),
simples('principal em grade: acrescentar filho chega na mesma celula da copia','auditoria 8 / 11417','probe',
 async q=>{const p=await q.newPage(),b=q.board({name:'Grade',w:200,h:100}),g=b.addGridLayout(); g.addColumn('flex',1); g.addColumn('flex',1); g.addRow('flex',1); g.appendChild(q.rect({name:'X'}),1,1); const H=q.comp('Grade',b),i=q.inst(H); await q.settle(); H.mainInstance().grid.appendChild(q.rect({name:'Novo'}),1,2); await q.sync(); return {page:p.id,H:H.mainInstance().id,alvo:i.id}},
 async(q,c)=>{const nomes=x=>q.s(x).children.map(s=>[s.name,s.layoutCell.row,s.layoutCell.column]); q.eq('2 filhos no principal',q.s(c.H).children.length,2); q.eq('celulas iguais',nomes(c.alvo),nomes(c.H)); q.valid()}),
// ---- desenhar por cima de copias
simples('desenhar um quadro sobre camada escondida da copia nao puxa os filhos dela','upstream 13174 (interface)','probe',
 [async q=>{const p=await q.newPage(),b=q.board({name:'Menu',w:300,h:300}),s=q.board({parent:b,name:'Secao',w:120,h:60}); s.x=b.x+90; s.y=b.y+120; for(const [k,dx] of [['Item1',10],['Item2',60]]){const it=q.board({parent:s,name:k,w:40,h:20,fill:'#ff0000'}); it.x=s.x+dx; it.y=s.y+20} const C=q.comp('Menu',b),i=q.inst(C,null,{x:2000,y:0}); await q.settle(); P(q,i,'Secao').hidden=true; await q.settle(); const antes=arv(q,i); penpot.selection=[]; penpot.viewport.zoom=1; penpot.viewport.center={x:2150,y:150}; await q.wt(800); return {page:p.id,copy:i.id,main:C.mainInstance().id,antes,n:p.root.children.length}},
  "v=g.get_by_test_id('viewport').bounding_box(); cx=v['x']+v['width']/2; cy=v['y']+v['height']/2; g.keyboard.press('b'); g.wait_for_timeout(500); g.mouse.move(cx-80,cy-50); g.mouse.down(); g.mouse.move(cx+80,cy+50,steps=12); g.mouse.up(); g.wait_for_timeout(2500)"],
 async(q,c)=>{const novos=q.pg(c.page).root.children.length+(q.s(c.copy).parent.id!==q.pg(c.page).root.id?1:0); q.ok('o quadro foi desenhado',novos>c.n,novos); q.eq('copia intacta',arv(q,c.copy),c.antes); q.valid()}),
simples('envolver uma camada da copia em booleana: nada muda na copia','upstream 10611 (sem trava no codigo)','probe',
 async q=>{const x=await cena(q,'nada'),antes=arv(q,x.alvo),r=await tenta(()=>penpot.createBoolean('union',[P(q,x.alvo,'X'),P(q,x.alvo,'Z')])); await q.settle(1000); return {...x,antes,r}},
 async(q,c)=>{q.note('resposta',c.r); q.eq('estrutura intacta',arv(q,c.alvo),c.antes); q.valid()}),
// ---- variantes fora do lugar
simples('transformar em variante com o principal em outra pagina: faz la ou avisa','auditoria 17','probe',
 async q=>{const x=await cena(q,'nada'),p2=await q.newPage('uso'),r=await tenta(()=>q.s(x.H).component().transformInVariant()); await q.settle(1200); return {...x,p2:p2.id,r}},
 async(q,c)=>{const v=q.s(c.H).component().isVariant(); q.ok('virou variante ou recusou com erro',v||c.r.startsWith('recusou'),{v,r:c.r}); q.eq('nenhum quadro solto na pagina aberta',q.pg(c.p2).root.children.map(s=>s.name),[]); q.eq('copia ligada',cid(q,c.alvo),cid(q,c.H)); q.valid()}),
simples('tirar uma variante do conjunto: vira componente comum e a copia segue ligada','upstream 13245, 13727','probe',
 async q=>{const p=await q.newPage(),f=c=>q.board({name:'Selo',w:60,h:30,fill:c}),v=await q.variants('Selo',['Estado'],[[['A'],f('#111111')],[['B'],f('#222222')],[['C'],f('#333333')]]),i=q.inst(q.s(v.main.B).component()); await q.settle(); const B=q.s(v.main.B); p.root.appendChild(B); B.y=300; await q.settle(); B.fills=cor('#ff0000'); await q.sync(); return {page:p.id,v,alvo:i.id}},
 async(q,c)=>{q.eq('B fora do conjunto',[q.s(c.v.main.B).component().isVariant(),q.s(c.v.box).children.length],[false,2]); q.eq('copia ligada',cid(q,c.alvo),cid(q,c.v.main.B)); q.eq('cor chega',q.fill(c.alvo),'#ff0000'); q.valid()}),
simples('mover um componente comum em uso para dentro do conjunto de variantes','upstream 13727','probe',
 async q=>{const p=await q.newPage(),f=c=>q.board({name:'Selo',w:60,h:30,fill:c}),v=await q.variants('Selo',['Estado'],[[['A'],f('#111111')],[['B'],f('#222222')]]),N1=q.comp('Novo',f('#333333')),i=q.inst(N1); await q.settle(); q.s(v.box).appendChild(N1.mainInstance()); await q.settle(1000); N1.mainInstance().fills=cor('#ff0000'); await q.sync(); return {page:p.id,v,m:N1.mainInstance().id,alvo:i.id}},
 async(q,c)=>{q.ok('virou variante',q.s(c.m).component().isVariant()); q.eq('3 variantes, valores sem repetir',[q.s(c.v.box).variants.variantComponents().length,new Set(q.s(c.v.box).variants.currentValues('Estado')).size],[3,3]); q.eq('cor chega',q.fill(c.alvo),'#ff0000'); q.valid()}),
// ---- pagina
simples('apagar a pagina dos principais: copias de outra pagina continuam','-','probe',
 async q=>{const p=await q.newPage(),A=peca(q,'PecaA','#888888'),H=q.comp('Fila',fila(q,A)),p2=await q.newPage('uso'),i=q.inst(H); await q.settle(); const antes=arv(q,i); p.remove(); await q.settle(2000); return {page:p2.id,alvo:i.id,antes,k:H.id,p1:p.id}},
 async(q,c)=>{q.ok('pagina apagada',!q.pg(c.p1)); q.eq('copia intacta',arv(q,c.alvo),c.antes); q.note('componente apagado?',q.L.deletedComponents.some(x=>x.id===c.k)); q.valid()}),
];
})()
