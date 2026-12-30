(()=>{
// S6: mudancas de estrutura em principais que ja tem copias. Caixa = Titulo (texto) + Miolo (quadro) + Rodape (retangulo)
let N=0; const id=()=>'S6-'+String(++N).padStart(2,'0');
const cor=h=>[{fillColor:h,fillOpacity:1}];
const tenta=async f=>{try{const r=await f(); return r===null?'nulo':'aceitou'}catch(e){return 'recusou: '+String((e&&e.message)||e).slice(0,160)}};
const cid=(q,x)=>{const c=q.s(x)&&q.s(x).component(); return c?c.id:null};
const arv=(q,x)=>(q.s(x).children||[]).map(function f(s){const k=s.children||[]; return k.length?[s.name,k.map(f)]:s.name});
const caixa=(q,o={})=>{const b=q.board({name:'Caixa',w:120,h:100,fill:'#ffffff',flex:o.solta?undefined:{dir:'column',gap:4,pad:8}}); const t=q.text('Titulo',{parent:b,name:'Titulo'}),m=q.board({parent:b,name:'Miolo',w:40,h:20,fill:'#dddddd'}),r=q.rect({parent:b,name:'Rodape',w:40,h:10});
 if(o.solta){t.x=b.x+10; t.y=b.y+5; m.x=b.x+10; m.y=b.y+30; r.x=b.x+10; r.y=b.y+70} if(o.icone){q.inst(o.icone,b).name='Icone'} if(o.grupo) penpot.group([t,m]).name='Grupo'; return b};
const icone=(q,n='Icone',c='#222222')=>{const b=q.board({name:n,w:16,h:16,fill:null}); q.rect({parent:b,name:'Forma',w:10,h:10,fill:c}); return q.comp(n,b)};
const tela=(q,C)=>{const t=q.board({name:'Tela',flex:{dir:'column',gap:8,pad:8}}); q.inst(C,t).name='Caixa'; return q.comp('Tela',t)};
// lugar: mesma | outra | nivel2 | nivel2fora. alvo = a copia da Caixa a conferir
const cena=async(q,lugar='mesma',o={})=>{const p=await q.newPage(),ic=o.icone?icone(q):null,C=q.comp('Caixa',caixa(q,{...o,icone:ic})),n2=lugar.startsWith('nivel2'),fora=lugar==='outra'||lugar==='nivel2fora'; const H=n2?tela(q,C):C,p2=fora?await q.newPage('uso'):null,i=q.inst(H); await q.settle(); const alvo=n2?q.path(i,'Caixa').id:i.id; if(o.antes){await o.antes(q,alvo); await q.settle()} if(p2) await q.open(p);
 return {page:(p2||p).id,p:p.id,fora,C:C.id,ic:ic&&ic.id,im:ic&&ic.mainInstance().id,main:C.mainInstance().id,copy:i.id,alvo}};
const espera=(q,x)=>x.fora?q.syncOff():q.sync();
const ligada=(q,c)=>{const solt=[]; q.walk(q.s(c.alvo),s=>{const r=q.raw(s.id); if(!r||!r.shapeRef) solt.push(s.name)}); q.eq('toda camada da copia aponta para o principal',solt,[])};
const igual=(q,c)=>{q.eq('estrutura da copia igual a do principal',arv(q,c.alvo),arv(q,c.main)); q.eq('tamanho igual ao principal',q.size(c.alvo),q.size(c.main)); ligada(q,c)};
const intacta=(q,c)=>{q.eq('estrutura da copia intacta',arv(q,c.alvo),c.antes); q.valid()};
const simples=(title,hint,kind,step,check)=>({id:id(),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
const P=(q,m,...n)=>q.path(m,...n);
const OPS=[
 ['acrescentar camada',{},(q,m)=>{q.rect({parent:m,name:'Novo',fill:'#00ff00'})},(q,m)=>q.kids(m).join()==='Titulo,Miolo,Rodape,Novo'],
 ['acrescentar copia de outro componente',{},(q,m)=>{const I=icone(q); q.inst(I,m)},(q,m)=>q.s(m).children.length===4&&q.s(m).children[3].isComponentHead()],
 ['remover camada',{},(q,m)=>P(q,m,'Miolo').remove(),(q,m)=>q.kids(m).join()==='Titulo,Rodape'],
 ['reordenar',{},(q,m)=>m.insertChild(0,P(q,m,'Rodape')),(q,m)=>q.kids(m).join()==='Rodape,Titulo,Miolo'],
 ['mover camada para quadro novo',{hint:'upstream 13698'},(q,m)=>{const b=q.board({parent:m,name:'Quadro',w:60,h:40}); b.appendChild(P(q,m,'Miolo'))},(q,m)=>!!P(q,m,'Quadro','Miolo')],
 ['agrupar duas camadas',{hint:'upstream 13698'},(q,m)=>{penpot.group([P(q,m,'Titulo'),P(q,m,'Miolo')]).name='Grupo'},(q,m)=>q.kids(m).join()==='Grupo,Rodape'],
 ['desagrupar',{grupo:1},(q,m)=>penpot.ungroup(P(q,m,'Grupo')),(q,m)=>q.kids(m).sort().join()==='Miolo,Rodape,Titulo'],
 ['mover camada para grupo existente',{grupo:1,hint:'upstream 13698'},(q,m)=>P(q,m,'Grupo').appendChild(P(q,m,'Rodape')),(q,m)=>!!P(q,m,'Grupo','Rodape')],
 ['envolver em um quadro flex',{hint:'upstream 13698'},(q,m)=>{const b=q.board({parent:m,name:'Linha',flex:{gap:4}}); b.appendChild(P(q,m,'Titulo')); b.appendChild(P(q,m,'Miolo'))},(q,m)=>q.kids(m).join()==='Rodape,Linha'&&q.kids(P(q,m,'Linha')).join()==='Titulo,Miolo'],
];
const LUG={mesma:'mesma pagina',outra:'outra pagina',nivel2:'copia aninhada (nivel 2)'};
const matriz=OPS.flatMap(([t,o,f,feito])=>Object.keys(LUG).map(l=>simples(t+' no principal, '+LUG[l],o.hint||(l==='outra'?'upstream 13536':'cascata'),!o.hint&&l==='mesma'?'control':'probe',
 async q=>{const x=await cena(q,l,o); await f(q,q.s(x.main)); await espera(q,x); return x},
 async(q,c)=>{q.ok('principal mudou como pedido',feito(q,c.main),arv(q,c.main)); igual(q,c); q.eq('raiz sem override',q.touched(c.alvo),[]); q.valid()})));
// override de texto na copia tem de sobreviver a mudanca de lugar da camada no principal
const sobrevive=OPS.filter(o=>['reordenar','agrupar duas camadas','envolver em um quadro flex'].includes(o[0])).map(([t,o,f])=>simples('texto da copia sobrevive a: '+t,'upstream 13917 (mesma familia)','probe',
 async q=>{const x=await cena(q,'mesma',{...o,antes:(q,a)=>{q.path(a,'Titulo').characters='Meu titulo'}}); await f(q,q.s(x.main)); await q.sync(); return x},
 async(q,c)=>{const t=q.find(c.alvo,'Meu titulo')||q.find(c.alvo,'Titulo'); q.eq('texto',t&&t.characters,'Meu titulo'); const nm=a=>JSON.parse(JSON.stringify(a).replace(/Meu titulo/g,'Titulo')); q.eq('estrutura',nm(arv(q,c.alvo)),nm(arv(q,c.main))); q.valid()})); // a 2.21 renomeia a camada junto com o texto
function igualNomes(q,c){q.eq('estrutura',arv(q,c.alvo),arv(q,c.main))}
// tentativas de mexer na estrutura de uma copia
const recusa=(title,hint,f,o={})=>simples('copia: '+title,hint,'probe',
 async q=>{const x=await cena(q,'mesma',{icone:1,...o}),antes=arv(q,x.alvo); const r=await tenta(()=>f(q,q.s(x.alvo))); await q.settle(1000); return {...x,antes,r}},
 async(q,c)=>{if(o.nota) q.note('resposta',c.r); else q.ok('recusou com erro claro',c.r.startsWith('recusou'),c.r); intacta(q,c); ligada(q,c)});
const esconde=(title,alvo,hint)=>simples('copia: '+title+' so esconde, e o principal continua chegando',hint,'probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}),antes=arv(q,x.alvo); P(q,x.alvo,alvo).remove(); await q.settle(); P(q,x.main,'Rodape').fills=cor('#ff0000'); await q.sync(); return {...x,antes}},
 async(q,c)=>{const s=P(q,c.alvo,alvo); q.ok('camada escondida, nao apagada',s&&s.hidden,s?{hidden:s.hidden}:'sumiu'); q.eq('principal chega',q.fill(P(q,c.alvo,'Rodape')),'#ff0000'); q.eq('principal intacto',P(q,c.main,alvo).hidden,false); intacta(q,c)});

return [...matriz,...sobrevive,
simples('controle: renomear camada no principal chega na copia','cascata','control',
 async q=>{const x=await cena(q); P(q,x.main,'Miolo').name='Conteudo'; await q.sync(); return x},
 async(q,c)=>{q.eq('nomes',q.kids(c.alvo),['Titulo','Conteudo','Rodape']); q.valid()}),
simples('ligar flex num principal sem layout','-','probe',
 async q=>{const x=await cena(q,'mesma',{solta:1}); const l=q.s(x.main).addFlexLayout(); l.dir='column'; l.rowGap=6; await q.sync(); return x},
 async(q,c)=>{igual(q,c); q.eq('direcao e gap',[q.s(c.alvo).flex&&q.s(c.alvo).flex.dir,q.s(c.alvo).flex&&q.s(c.alvo).flex.rowGap],['column',6]); q.valid()}),
simples('depois de agrupar, mudar cor da camada agrupada continua chegando (nivel 2, outra pagina)','upstream 13698, 13536','probe',
 async q=>{const x=await cena(q,'nivel2fora'); penpot.group([P(q,x.main,'Titulo'),P(q,x.main,'Miolo')]).name='Grupo'; await q.syncOff(); P(q,x.main,'Grupo','Miolo').fills=cor('#ff0000'); await q.syncOff(); return x},
 async(q,c)=>{igual(q,c); const m=P(q,c.alvo,'Grupo','Miolo'); q.eq('cor',m&&q.fill(m),'#ff0000'); q.valid()}),
simples('agrupar no principal e desfazer (Ctrl+Z): copia volta igual','upstream 13698','probe',
 [async q=>{const x=await cena(q); penpot.group([P(q,x.main,'Titulo'),P(q,x.main,'Miolo')]); await q.sync(); return {...x,meio:q.kids(x.main).length}},"g.keyboard.press('Control+z'); g.wait_for_timeout(3000)"],
 async(q,c)=>{q.eq('agrupou antes',c.meio,2); q.eq('principal voltou',q.kids(c.main),['Titulo','Miolo','Rodape']); igualNomes(q,c); ligada(q,c); q.valid()}),
// ---- mascara, booleana, caminho
simples('virar mascara um grupo do principal','-','probe',
 async q=>{const x=await cena(q,'mesma',{grupo:1}); P(q,x.main,'Grupo').makeMask(); await q.sync(); return x},
 async(q,c)=>{q.eq('mascara no principal e na copia',[c.main,c.alvo].map(m=>P(q,m,'Grupo').isMask()),[true,true]); igualNomes(q,c); q.valid()}),
simples('criar booleana no principal','upstream 13698 (mesma familia)','probe',
 async q=>{const x=await cena(q,'mesma',{solta:1}); const r=q.rect({parent:q.s(x.main),name:'R2',w:30,h:30}); r.x=P(q,x.main,'Rodape').x+20; r.y=P(q,x.main,'Rodape').y-5; await q.sync(); penpot.createBoolean('union',[P(q,x.main,'Rodape'),r]).name='Uniao'; await q.sync(); return x},
 async(q,c)=>{const b=P(q,c.alvo,'Uniao'); q.ok('uniao na copia',b); igualNomes(q,c); q.eq('tamanho',b&&q.size(b),q.size(P(q,c.main,'Uniao'))); ligada(q,c); q.valid()}),
simples('mexer numa peca da booleana no principal refaz a da copia','-','probe',
 async q=>{const p=await q.newPage(),b=q.board({name:'Caixa',w:120,h:100}),r1=q.rect({parent:b,name:'R1',w:30,h:30}),r2=q.rect({parent:b,name:'R2',w:30,h:30}); r1.x=b.x+10; r1.y=b.y+10; r2.x=b.x+25; r2.y=b.y+25; penpot.createBoolean('union',[r1,r2]).name='Uniao'; const C=q.comp('Caixa',b),i=q.inst(C); await q.settle(); const m=C.mainInstance(); P(q,m,'Uniao','R2').resize(60,30); await q.sync(); return {page:p.id,main:m.id,alvo:i.id}},
 async(q,c)=>{const w=x=>q.size(P(q,x,'Uniao')); q.eq('principal',w(c.main),[75,45]); q.eq('copia',w(c.alvo),[75,45]); igualNomes(q,c); q.valid()}),
simples('mudar o desenho de um caminho (path) no principal','-','probe',
 async q=>{const p=await q.newPage(),b=q.board({name:'Caixa',w:120,h:100}),t=penpot.createPath(); t.name='Seta'; t.d='M0 0 L20 0 L10 20 Z'; b.appendChild(t); t.x=b.x+10; t.y=b.y+10; const C=q.comp('Caixa',b),i=q.inst(C); await q.settle(); const s=P(q,C.mainInstance(),'Seta'),x=s.x,y=s.y; s.d=`M${x} ${y} L${x+60} ${y} L${x+30} ${y+20} Z`; await q.sync(); return {page:p.id,main:C.mainInstance().id,alvo:i.id}},
 async(q,c)=>{q.eq('principal',q.size(P(q,c.main,'Seta')),[60,20]); q.eq('copia',q.size(P(q,c.alvo,'Seta')),[60,20]); q.valid()}),
// ---- mover, apagar, restaurar o principal
simples('controle: por o principal dentro de um quadro de organizacao','-','control',
 async q=>{const x=await cena(q),b=q.board({name:'Secao',w:400,h:300,y:400}); b.appendChild(q.s(x.main)); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return x},
 async(q,c)=>{q.eq('cor',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); igual(q,c); q.valid()}),
simples('mover o principal para outra pagina pela API: move ou recusa sem estragar','upstream 13412','probe',
 async q=>{const x=await cena(q),antes=arv(q,x.alvo),p2=await q.newPage('destino'); const r=await tenta(()=>p2.root.appendChild(q.s(x.main))); await q.settle(); return {...x,antes,r}},
 async(q,c)=>{q.ok('erro claro ou moveu',c.r.startsWith('recusou')||cid(q,c.main)===c.C,c.r); q.eq('componente vivo',cid(q,c.alvo),c.C); intacta(q,c)}),
simples('recortar e colar o principal em outra pagina: copia continua ligada','upstream 13412 (interface)','probe',
 [async q=>{const x=await cena(q),p2=await q.newPage('destino'); await q.open(x.p); penpot.selection=[q.s(x.main)]; await q.wt(500); return {...x,p2:p2.id}},"g.keyboard.press('Control+x'); g.wait_for_timeout(3000)",async(q,c)=>{await q.open(c.p2)},"g.keyboard.press('Control+v'); g.wait_for_timeout(3500)",
  async(q,c)=>{const k=q.L.components.find(x=>x.id===c.C),m=k&&k.mainInstance(); if(!m) return {m:null}; const r=await tenta(()=>{P(q,m,'Miolo').fills=cor('#ff0000')}); await q.syncOff(); return {m:m.id,r}}],
 async(q,c)=>{q.ok('mesmo componente na pagina de destino',c.m&&q.pg(c.p2).getShapeById(c.m)); q.eq('copia ligada a ele',cid(q,c.alvo),c.C); q.eq('mudanca chega',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); q.valid()}),
...[['a peca principal da tela',(q,x)=>q.s(x.main).remove()],['o componente na biblioteca',(q,x)=>q.s(x.main).component().remove()]].map(([t,f])=>simples('apagar '+t+': copia fica como estava','upstream 13412','probe',
 async q=>{const x=await cena(q),antes=arv(q,x.alvo); f(q,x); await q.sync(); return {...x,antes}},
 async(q,c)=>{q.eq('fora da lista, dentro dos apagados',[q.L.components.some(k=>k.id===c.C),q.L.deletedComponents.some(k=>k.id===c.C)],[false,true]); q.eq('cor da copia',q.fill(P(q,c.alvo,'Miolo')),'#dddddd'); intacta(q,c)})),
simples('restaurar o componente apagado: copia volta a receber mudancas','-','probe',
 async q=>{const x=await cena(q); q.s(x.main).remove(); await q.sync(); const k=q.L.deletedComponents.find(k=>k.id===x.C); k.restore(); await q.sync(); const v=q.L.components.find(k=>k.id===x.C),m=v&&v.mainInstance(); if(m){P(q,m,'Miolo').fills=cor('#ff0000'); await q.sync()} return {...x,m:m&&m.id}},
 async(q,c)=>{q.ok('restaurado',c.m); q.eq('cor na copia',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); q.eq('estrutura',c.m&&arv(q,c.m),arv(q,c.alvo)); q.valid()}),
simples('instanciar componente apagado: recusa ou cria copia valida','-','probe',
 async q=>{const x=await cena(q); q.s(x.main).remove(); await q.sync(); let n=null; const r=await tenta(()=>{n=q.L.deletedComponents.find(k=>k.id===x.C).instance()}); await q.settle(); return {...x,r,n:n&&n.id}},
 async(q,c)=>{q.note('resposta',c.r); q.ok('recusou, ou a copia nova tem conteudo',c.r.startsWith('recusou')||(q.s(c.n)&&q.s(c.n).children.length===3),c.r); q.valid()}),
simples('apagar a base usada dentro de outro principal','-','probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}),antes=arv(q,x.alvo); q.s(x.im).remove(); await q.sync(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,antes}},
 async(q,c)=>{q.eq('principal hospedeiro intacto',arv(q,c.main),c.antes); q.eq('hospedeiro ainda chega na copia',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); intacta(q,c)}),
// ---- desligar
simples('desligar a copia: para de receber, e a peca aninhada segue ligada a base','-','probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}),antes=arv(q,x.alvo); q.s(x.alvo).detach(); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); P(q,x.im,'Forma').fills=cor('#00ff00'); await q.sync(); return {...x,antes}},
 async(q,c)=>{q.eq('nao e mais copia',q.s(c.alvo).isComponentCopyInstance(),false); q.eq('Miolo parado',q.fill(P(q,c.alvo,'Miolo')),'#dddddd'); q.eq('icone segue a base',q.fill(P(q,c.alvo,'Icone','Forma')),'#00ff00'); intacta(q,c)}),
simples('desligar a peca aninhada dentro de uma copia: o resto continua recebendo','-','probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}),antes=arv(q,x.alvo); const r=await tenta(()=>P(q,x.alvo,'Icone').detach()); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,antes,r}},
 async(q,c)=>{q.note('resposta',c.r); q.eq('Miolo recebe',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); intacta(q,c)}),
simples('desligar a peca aninhada no principal: copias acompanham','-','probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}); P(q,x.main,'Icone').detach(); await q.sync(); P(q,x.main,'Icone','Forma').fills=cor('#ff0000'); await q.sync(); return x},
 async(q,c)=>{igualNomes(q,c); q.eq('sem ligacao no principal e na copia',[c.main,c.alvo].map(m=>P(q,m,'Icone').isComponentHead()),[false,false]); q.eq('cor chega',q.fill(P(q,c.alvo,'Icone','Forma')),'#ff0000'); q.valid()}),
// ---- duplicar
simples('controle: duplicar copia com override mantem ligacao e override','-','control',
 async q=>{const x=await cena(q,'mesma',{antes:(q,a)=>{P(q,a,'Titulo').characters='Meu titulo'}}); const d=q.s(x.alvo).clone(); d.y=300; await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,d:d.id}},
 async(q,c)=>{q.eq('ligada',cid(q,c.d),c.C); q.eq('override e cascata',[P(q,c.d,'Titulo').characters,q.fill(P(q,c.d,'Miolo'))],['Meu titulo','#ff0000']); q.valid()}),
simples('duplicar o principal cria uma copia ligada','como no Figma','probe',
 async q=>{const x=await cena(q),d=q.s(x.main).clone(); d.y=300; await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,d:d.id}},
 async(q,c)=>{q.eq('copia do mesmo componente',[q.s(c.d).isComponentCopyInstance(),cid(q,c.d)],[true,c.C]); q.eq('recebe a cor',q.fill(P(q,c.d,'Miolo')),'#ff0000'); q.valid()}),
simples('component.duplicate cria componente independente, com a base ainda ligada','-','probe',
 async q=>{const x=await cena(q,'mesma',{icone:1}),D=q.s(x.main).component().duplicate(); await q.settle(1000); const d=D.mainInstance(); P(q,d,'Miolo').fills=cor('#ff0000'); P(q,x.im,'Forma').fills=cor('#00ff00'); await q.sync(); return {...x,D:D.id,d:d.id}},
 async(q,c)=>{q.ok('outro componente',c.D!==c.C); q.eq('so o novo mudou',[c.d,c.main,c.alvo].map(m=>q.fill(P(q,m,'Miolo'))),['#ff0000','#dddddd','#dddddd']); q.eq('base chega nos tres',[c.d,c.main,c.alvo].map(m=>q.fill(P(q,m,'Icone','Forma'))),['#00ff00','#00ff00','#00ff00']); q.valid()}),
// ---- criar componente a partir de copias
simples('controle: componente feito de um quadro com copias dentro','modular','control',
 async q=>{const x=await cena(q),T=tela(q,q.s(x.main).component()),t=q.inst(T); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,t:t.id}},
 async(q,c)=>{q.eq('cor em 2 niveis',q.fill(P(q,c.t,'Caixa','Miolo')),'#ff0000'); q.eq('peca ligada',cid(q,P(q,c.t,'Caixa')),c.C); q.valid()}),
simples('componente feito de varias pecas soltas, uma delas copia','-','probe',
 async q=>{const x=await cena(q),r=q.rect({name:'Solto'}); r.x=q.s(x.alvo).x+20; r.y=150; const T=q.L.createComponent([q.s(x.alvo),r]); await q.settle(); const t=q.inst(T); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,t:t.id}},
 async(q,c)=>{q.eq('duas pecas',q.kids(c.t).sort(),['Caixa','Solto']); q.eq('cor chega',q.fill(P(q,c.t,'Caixa','Miolo')),'#ff0000'); q.valid()}),
simples('componente feito direto de uma copia: envolve e continua ligado','-','probe',
 async q=>{const x=await cena(q),T=q.L.createComponent([q.s(x.alvo)]); await q.settle(); const t=q.inst(T); await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return {...x,T:T.id,t:t.id}},
 async(q,c)=>{q.ok('componente novo',c.T!==c.C); q.eq('contem a copia original',[q.s(c.t).children.length,cid(q,q.s(c.t).children[0])],[1,c.C]); q.eq('cor chega',q.fill(P(q,q.s(c.t).children[0],'Miolo')),'#ff0000'); q.valid()}),
simples('renomear componente em uso','-','probe',
 async q=>{const x=await cena(q); q.s(x.main).component().name='Cartao'; await q.settle(); P(q,x.main,'Miolo').fills=cor('#ff0000'); await q.sync(); return x},
 async(q,c)=>{q.eq('componente e principal',[q.s(c.main).component().name,q.s(c.main).name],['Cartao','Cartao']); q.eq('copia ligada',cid(q,c.alvo),c.C); q.note('nome da copia',q.s(c.alvo).name); q.eq('cor',q.fill(P(q,c.alvo,'Miolo')),'#ff0000'); q.valid()}),
// ---- mexer na estrutura da copia
recusa('por camada nova na raiz (appendChild)','upstream 4631, 10611',(q,a)=>a.appendChild(q.rect({name:'Intruso'}))),
recusa('por camada nova num quadro interno','upstream 4631, 10611',(q,a)=>P(q,a,'Miolo').insertChild(0,q.rect({name:'Intruso'}))),
recusa('tirar camada para a pagina','upstream 10611',(q,a)=>penpot.currentPage.root.appendChild(P(q,a,'Miolo'))),
recusa('reordenar camada (setParentIndex)','upstream 10611',(q,a)=>P(q,a,'Miolo').setParentIndex(0)),
recusa('trazer camada para a frente (bringToFront)','upstream 10611 (sem trava no codigo)',(q,a)=>P(q,a,'Titulo').bringToFront(),{nota:1}),
recusa('agrupar camadas','upstream 10611',(q,a)=>penpot.group([P(q,a,'Titulo'),P(q,a,'Miolo')])),
recusa('duplicar camada de dentro','upstream 10611',(q,a)=>P(q,a,'Miolo').clone(),{nota:1}),
recusa('criar componente de camada de dentro','upstream 10611',(q,a)=>q.L.createComponent([P(q,a,'Miolo')])),
esconde('apagar camada','Miolo','upstream 10611'),
esconde('apagar peca aninhada','Icone','upstream 10611'),
];
})()
