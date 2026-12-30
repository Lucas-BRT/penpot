(()=>{
// ---- ajudantes deste arquivo (medidas sempre calculadas a partir dos filhos lidos ao vivo)
const LONGO='Um rótulo bem mais comprido que antes', r1=n=>+n.toFixed(1);
const G=l=>{let n=0; return (title,hint,kind,steps,check)=>({id:`S7-${l}${++n}`,title,hint,kind,steps:[].concat(steps),check})};
const flow=b=>(b.children||[]).filter(x=>!x.hidden&&!(x.layoutChild&&x.layoutChild.absolute));
const mw=x=>x.width+x.layoutChild.leftMargin+x.layoutChild.rightMargin, mh=x=>x.height+x.layoutChild.topMargin+x.layoutChild.bottomMargin;
const soma=a=>a.reduce((x,y)=>x+y,0);
// tamanho que um conteiner "ajustar ao conteudo" deveria ter
const hug=(q,id)=>{const b=q.s(id),f=b.flex,k=flow(b),row=f.dir.startsWith('row'),P=q.pads(b),g=(row?f.columnGap:f.rowGap)*(k.length-1);
 return [(row?soma(k.map(mw))+g:Math.max(...k.map(mw)))+P[1]+P[3],(row?Math.max(...k.map(mh)):soma(k.map(mh))+g)+P[0]+P[2]]};
// percorre a arvore e lista tudo que nao fecha: hug != soma dos filhos, fill que nao preenche, filho fora do lugar
const erros=(q,id)=>{const E=[],p=(b,k,got,want)=>{if(Math.abs(got-want)>0.8) E.push([b.name,k,r1(got),r1(want)])};
 q.walk(q.s(id),b=>{const f=b.type==='board'&&b.flex; if(!f||b.hidden||f.wrap==='wrap') return; const k=flow(b); if(!k.length) return;
  const row=f.dir.startsWith('row'),[W,H]=hug(q,b),P=q.pads(b),g=row?f.columnGap:f.rowGap,lim=x=>{const l=x.layoutChild; return row?(l.minWidth||l.maxWidth):(l.minHeight||l.maxHeight)};
  const L=b.layoutChild||{}; if(f.horizontalSizing==='auto'&&!L.minWidth&&!L.maxWidth) p(b,'hug largura',b.width,W); if(f.verticalSizing==='auto'&&!L.minHeight&&!L.maxHeight) p(b,'hug altura',b.height,H);
  const main=row?'horizontalSizing':'verticalSizing',cross=row?'verticalSizing':'horizontalSizing',cheio=k.filter(x=>x.layoutChild[main]==='fill');
  if(cheio.length&&!k.some(lim)&&f[main]!=='auto') p(b,'fill nao preenche',row?W:H,row?b.width:b.height);
  for(const x of k) if(x.layoutChild[cross]==='fill') p(x,'fill cruzado',row?mh(x):mw(x),row?b.height-P[0]-P[2]:b.width-P[1]-P[3]);
  if(f.justifyContent==='start'&&!f.dir.endsWith('reverse')){let cur=row?b.x+P[3]:b.y+P[0]; for(const x of k){const l=x.layoutChild; cur+=row?l.leftMargin:l.topMargin; p(x,'posicao',row?x.x:x.y,cur); cur+=row?x.width+l.rightMargin+g:x.height+l.bottomMargin+g}}
 }); return E};
const fecha=(q,id,n)=>q.eq((n||'layout')+': toda medida e posição fecha com os filhos',erros(q,id).slice(0,6),[]);
// Button > N1(linha) > N2(coluna) ... ; cada nivel e um componente com a peca de baixo + um irmao
const cadeia=async(q,n)=>{const cs=[q.comp('Button',q.button({label:'Ok'}))]; for(let i=1;i<n;i++){const b=q.board({name:'Nivel'+i,flex:{dir:i%2?'row':'column',gap:8,pad:10,align:'start'}}); q.inst(cs[i-1],b); q.rect({parent:b,name:'Irmao'}); cs.push(q.comp('Nivel'+i,b))} await q.settle(); return cs};
const tela=(q,c,o={})=>{const s=q.board({name:'Tela',w:o.w||400,h:o.h||200,fill:'#ffffff',flex:{dir:o.dir||'row',gap:8,pad:10,align:o.align||'start',h:o.sh,v:o.sv}}); const i=q.inst(c,s); if(o.item) q.item(i,o.item); const d=q.rect({parent:s,name:'Depois'}); return {s,i,d}};
const L=(b)=>b.layoutChild;
const duas=async(q)=>{const a=await q.newPage('base'); return {a,nova:()=>q.newPage('tela')}};
const refTexto=async(q,t,o={})=>{const r=q.text(t,{name:'Ref',fill:'#111111',size:o.size}); r.x=0; r.y=900; await q.settle(); return r.id};
const R=[];

// ==================== A: hug / fill / fixo no mesmo eixo e no eixo cruzado
{const c=G('A');
for(const dir of ['row','column']){const row=dir==='row',nome=row?'linha':'coluna',mk=row?'h':'v',ck=row?'v':'h';
 R.push(c(`${nome} fixa: fixo + ajustar + preencher; o que preenche ocupa a sobra`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',w:400,h:400,flex:{dir,gap:8,pad:10,align:'start',h:'fix',v:'fix'}}); q.rect({parent:b,name:'Fixo',w:40,h:40}); q.button({parent:b}); q.item(q.rect({parent:b,name:'Cheio'}),{[mk]:'fill'}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>{q.eq('caixa não muda',q.size(c.b),[400,400]); q.ok('sobra ocupada',q.s(c.b).children[2][row?'width':'height']>100); fecha(q,c.b)}));
 R.push(c(`${nome} fixa: dois que preenchem dividem por igual`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',w:400,h:400,flex:{dir,gap:10,pad:10,align:'start',h:'fix',v:'fix'}}); q.rect({parent:b,name:'Fixo',w:40,h:40}); for(const n of ['A','B']) q.item(q.rect({parent:b,name:n}),{[mk]:'fill'}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>{const k=q.s(c.b).children,d=row?'width':'height'; q.eq('A = B',k[1][d],k[2][d]); q.eq('metade da sobra',k[1][d],(400-20-20-40)/2); fecha(q,c.b)}));
 R.push(c(`${nome} que se ajusta: soma dos filhos`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir,gap:8,pad:[4,10,6,14],align:'start'}}); q.rect({parent:b,name:'Fixo',w:40,h:30}); q.button({parent:b}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>{fecha(q,c.b)}));
 R.push(c(`${nome} que se ajusta com UM só filho "preencher" no mesmo eixo não desaba`,'upstream 13403 / armadilha fill em fit','probe',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir,gap:8,pad:10,align:'start'}}); const f=q.rect({parent:b,name:'Cheio',w:60,h:50}); await q.settle(); q.item(f,{[mk]:'fill'}); await q.settle(); return {page:p.id,b:b.id,f:f.id}},
  async(q,c)=>{const d=row?'width':'height'; q.eq('filho mantém o tamanho que tinha',q.s(c.f)[d],row?60:50); q.eq('caixa em volta do filho',q.s(c.b)[d],q.s(c.f)[d]+20); q.note('sizing [caixa, filho]',[q.s(c.b).flex[row?'horizontalSizing':'verticalSizing'],L(q.s(c.f))[row?'horizontalSizing':'verticalSizing']])}));
 if(row) R.push(c(`${nome} que se ajusta: fixo + preencher no mesmo eixo continua visível`,'upstream 13403','probe',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir,gap:8,pad:10,align:'start'}}); q.rect({parent:b,name:'Fixo',w:40,h:40}); const f=q.rect({parent:b,name:'Cheio',w:60,h:50}); await q.settle(); q.item(f,{[mk]:'fill'}); await q.settle(); return {page:p.id,b:b.id,f:f.id}},
  async(q,c)=>{const d=row?'width':'height'; q.ok('filho não some',q.s(c.f)[d]>=10,q.s(c.f)[d]); q.eq('caixa = soma',q.s(c.b)[d],hug(q,c.b)[row?0:1])}));
 R.push(c(`${nome} que se ajusta no eixo cruzado: quem preenche acompanha o irmão maior`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir,gap:8,pad:10,align:'start'}}); q.rect({parent:b,name:'Maior',w:70,h:70}); q.item(q.rect({parent:b,name:'Cheio'}),{[ck]:'fill'}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>{q.eq('acompanha',q.s(c.b).children[1][row?'height':'width'],70); fecha(q,c.b)}));
 if(row) R.push(c(`${nome}: cópia "preencher" sozinha dentro de caixa que se ajusta não desaba`,'upstream 13403','probe',
  async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button()); const b=q.board({name:'Caixa',flex:{dir,gap:8,pad:10,align:'start'}}); const i=q.inst(k,b); await q.settle(); q.item(i,{[mk]:'fill'}); await q.settle(); return {page:p.id,b:b.id,i:i.id,main:k.mainInstance().id}},
  async(q,c)=>{const d=row?'width':'height'; q.eq('cópia do tamanho do principal',q.s(c.i)[d],q.s(c.main)[d]); q.eq('caixa em volta',q.s(c.b)[d],q.s(c.i)[d]+20); q.valid()}));
}
// preencher em cadeia, 1 a 4 niveis de componentes, tela redimensionada
for(const n of [1,2,4]) R.push(c(`redimensionar a tela refaz ${n} nível(is) de cópias "preencher"`,'-','control',
 async q=>{const p=await q.newPage(); let k=null; for(let i=1;i<=n;i++){const b=q.board({name:'Faixa'+i,w:200,h:40,flex:{gap:8,pad:8,h:'fix'}}); if(k) q.item(q.inst(k,b),{h:'fill'}); else q.item(q.rect({parent:b,name:'Barra'}),{h:'fill'}); q.rect({parent:b,name:'Irmao'}); k=q.comp('Faixa'+i,b)}
  const t=tela(q,k,{w:400,sh:'fix',item:{h:'fill'}}); await q.settle(); const antes=t.i.width; t.s.resize(640,200); await q.settle(); return {page:p.id,s:t.s.id,i:t.i.id,antes}},
 async(q,c)=>{q.eq('cópia cresceu 240',q.s(c.i).width-c.antes,240); q.eq('peça mais funda',q.find(c.i,'Barra').width,640-20-28-n*(16+28)); fecha(q,c.s); q.valid()}));
}

// ==================== B: texto muda -> botao, pais e irmaos acompanham
{const c=G('B');
const texto=(n,modo)=>c(`rótulo maior ${({copia:'na cópia',mesma:'no principal, mesma página',outra:'no principal, cópias em outra página'})[modo]}: ${n} nível(is) crescem e empurram o irmão`,'upstream 13039, 7589'+(modo==='outra'?', 13536 / auditoria 7, 18':''),'probe',
 async q=>{const p1=await q.newPage('base'); const cs=await cadeia(q,n),base=cs[0].mainInstance().id; const p2=modo==='outra'?await q.newPage('tela'):p1; const t=tela(q,cs[n-1]); await q.settle(); const antes=t.i.width,ref=await refTexto(q,LONGO);
  if(modo==='copia'){q.find(t.i,'Label').characters=LONGO; await q.sync()} else {await q.open(p1.id); q.find(base,'Label').characters=LONGO; await (modo==='outra'?q.syncOff():q.sync())}
  const e=erros(q,t.s.id); await q.open(p2.id); await q.settle(); return {page:p2.id,s:t.s.id,i:t.i.id,main:base,topo:cs[n-1].mainInstance().id,ref,antes,e}},
 async(q,c)=>{const l=q.find(c.i,'Label'); q.eq('texto',l.characters,LONGO); q.eq('largura do texto = referência',l.width,q.s(c.ref).width,1.5); if(n===1||modo!=='copia') q.ok('peça cresceu',q.s(c.i).width>c.antes+20,[c.antes,q.s(c.i).width]); fecha(q,c.s,'tela'); if(modo==='copia') q.eq('principal intacto',q.find(c.main,'Label').characters,'Ok'); else {fecha(q,c.topo,'principal do topo'); q.eq('cópia do tamanho do principal',q.size(c.i),q.size(c.topo))} if(c.e.length) q.note('desajustes antes de abrir a página',c.e.slice(0,3)); q.valid()});
for(const [modo,ns] of [['mesma',[1,2,4]],['copia',[1,4]],['outra',[1,2,4]]]) for(const n of ns) R.push(texto(n,modo));
R.push(c('rótulo menor no principal encolhe cópia, pais e puxa o irmão','upstream 13039','probe',
 async q=>{const p=await q.newPage(); const cs=await cadeia(q,3),base=cs[0].mainInstance(); q.find(base,'Label').characters=LONGO; await q.sync(); const t=tela(q,cs[2]); await q.settle(); const antes=t.i.width; q.find(base,'Label').characters='Ok'; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,antes}},
 async(q,c)=>{q.eq('texto',q.find(c.i,'Label').characters,'Ok'); q.ok('encolheu',q.s(c.i).width<c.antes-20,[c.antes,q.s(c.i).width]); fecha(q,c.s); q.valid()}));
R.push(c('fonte maior no principal: cópias em 3 níveis crescem nos dois eixos','upstream 13039','probe',
 async q=>{const p=await q.newPage(); const cs=await cadeia(q,3),base=cs[0].mainInstance(); const t=tela(q,cs[2]); await q.settle(); q.find(base,'Label').fontSize='28'; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:base.id}},
 async(q,c)=>{const a=q.find(c.i,'Label'),b=q.find(c.main,'Label'); q.eq('fonte',a.fontSize,'28'); q.eq('texto mede igual ao principal',q.size(a),q.size(b)); fecha(q,c.s); q.valid()}));
R.push(c('token de fonte muda: texto, botão, pais e irmão acompanham','upstream 13039','probe',
 async q=>{const p=await q.newPage(); await q.tok('fontSizes','f',14); const cs=await cadeia(q,3),base=cs[0].mainInstance(); await q.apply(q.find(base,'Label'),'f',['fontSize']); const t=tela(q,cs[2]); await q.sync(); const antes=t.i.width; await q.setTok('f',30); return {page:p.id,s:t.s.id,i:t.i.id,main:base.id,antes}},
 async(q,c)=>{q.eq('fonte',q.find(c.i,'Label').fontSize,'30'); q.ok('cresceu',q.s(c.i).width>c.antes+5,[c.antes,q.s(c.i).width]); q.eq('igual ao principal',q.size(q.find(c.i,'Button')),q.size(c.main)); fecha(q,c.s); q.valid()}));
R.push(c('rótulo muda só numa variante: as outras variantes não mudam de tamanho nem ficam por baixo','upstream 7589, 7372','probe',
 async q=>{const p=await q.newPage(); const v=await q.variants('Btn',['State'],[[['Default'],q.button()],[['Hover'],q.button({fill:'#00aa00'})]]); await q.settle(); const h=q.s(v.main.Hover),antes=q.size(h); q.find(v.main.Default,'Label').characters=LONGO; await q.sync(); return {page:p.id,box:v.box,def:v.main.Default,hov:v.main.Hover,antes}},
 async(q,c)=>{const h=q.s(c.hov),d=q.s(c.def); q.eq('outra variante do mesmo tamanho',q.size(h),c.antes); q.eq('texto da outra',q.find(c.hov,'Label').characters,'Button'); fecha(q,c.def); q.ok('sem sobreposição',d.x+d.width<=h.x+.6||h.x+h.width<=d.x+.6||d.y+d.height<=h.y+.6||h.y+h.height<=d.y+.6); q.valid()}));
R.push(c('texto trocado na cópia sobrevive e continua medido certo depois de o principal mudar a cor','upstream 13036, 8826','probe',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const t=tela(q,k); await q.settle(); q.find(t.i,'Label').characters=LONGO; await q.sync(); const ref=await refTexto(q,LONGO); k.mainInstance().fills=[{fillColor:'#aa0000',fillOpacity:1}]; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,ref}},
 async(q,c)=>{q.eq('cor chegou',q.fill(c.i),'#aa0000'); q.eq('texto mantido',q.find(c.i,'Label').characters,LONGO); q.eq('medida',q.find(c.i,'Label').width,q.s(c.ref).width,1.5); fecha(q,c.s); q.valid()}));
}

// ==================== C: padding / gap / tamanho da base refaz as telas
{const c=G('C');
const base=(n,rot,muda,o={})=>c(`${rot}: ${n} nível(is), ${o.outra?'cópias em outra página':'mesma página'}`,o.outra?'upstream 13536 / auditoria 7, 18':'-',o.outra?'probe':'control',
 async q=>{const p1=await q.newPage('base'); const cs=await cadeia(q,n),b=cs[0].mainInstance().id; const p2=o.outra?await q.newPage('tela'):p1; const t=tela(q,cs[n-1]); await q.settle(); const antes=q.size(t.i); await q.open(p1.id); muda(q,q.s(b),q.s(cs[n-1].mainInstance().id)); await (o.outra?q.syncOff():q.sync()); const e=erros(q,t.s.id); await q.open(p2.id); await q.settle(); return {page:p2.id,s:t.s.id,i:t.i.id,topo:cs[n-1].mainInstance().id,main:b,antes,e}},
 async(q,c)=>{q.ok('mudou de tamanho',JSON.stringify(q.size(c.i))!==JSON.stringify(c.antes),[c.antes,q.size(c.i)]); q.eq('cópia = principal',q.size(c.i),q.size(c.topo)); q.eq('padding da base',q.pads(q.find(c.i,'Button')),q.pads(c.main)); fecha(q,c.s,'tela'); fecha(q,c.topo,'principal'); if(c.e.length) q.note('desajustes antes de abrir a página',c.e.slice(0,3)); q.valid()});
const pad=(q,b)=>{b.flex.leftPadding=40; b.flex.topPadding=20}, gap=(q,b,t)=>{t.flex.columnGap=30; t.flex.rowGap=30};
R.push(base(2,'padding da base muda',pad)); for(const n of [1,3]) R.push(base(n,'padding da base muda',pad,{outra:1})); R.push(base(2,'espaçamento do nível muda',gap)); R.push(base(3,'espaçamento do nível muda',gap,{outra:1}));
const tk=(aberta,depois)=>c(`token de padding muda com a página ${aberta} aberta${depois?' e depois outra edição no principal':''}: tudo se refaz`,depois?'auditoria 18, 7':'auditoria 7 / upstream 13536','probe',
 async q=>{const p1=await q.newPage('base'); await q.tok('spacing','p',10); const cs=await cadeia(q,2),b=cs[0].mainInstance().id; await q.apply(b,'p',['paddingTop','paddingRight','paddingBottom','paddingLeft']); await q.sync(); const p2=await q.newPage('tela'); const t=tela(q,cs[1]); await q.settle(); await q.open(aberta==='dos principais'?p1.id:p2.id); await q.setTok('p',32); await q.syncOff();
  const topo=cs[1].mainInstance().id,e=[...erros(q,t.s.id),...erros(q,topo)]; await q.open(p1.id); await q.settle(); if(depois){q.s(b).fills=[{fillColor:'#aa0000',fillOpacity:1}]; await q.syncOff()} await q.open(p2.id); await q.settle(); return {page:p2.id,s:t.s.id,i:t.i.id,topo,main:b,e}},
 async(q,c)=>{const b=q.find(c.i,'Button'); q.eq('padding na cópia',q.pads(b),[32,32,32,32]); q.eq('token na cópia',q.tk(b,'paddingLeft'),q.T('p')); q.eq('largura do botão',b.width,q.find(b,'Label').width+64,1); if(depois) q.eq('cor chegou',q.fill(b),'#aa0000'); fecha(q,c.s,'tela'); fecha(q,c.topo,'principal'); if(c.e.length) q.note('desajustes antes de abrir as páginas',c.e.slice(0,4)); q.valid()});
R.push(tk('dos principais'),tk('das telas'),tk('das telas',true));
}

// ==================== D: minimo e maximo
{const c=G('D');
for(const row of [true,false]){const d=row?'width':'height',k=row?'h':'v',W=row?'Width':'Height',nome=row?'largura':'altura',i=row?0:1;
 R.push(c(`${nome} máxima com "preencher": sobra vai para o outro que preenche`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',w:400,h:400,flex:{dir:row?'row':'column',gap:10,pad:10,align:'start',h:'fix',v:'fix'}}); q.item(q.rect({parent:b,name:'A'}),{[k]:'fill',['max'+W]:100}); q.item(q.rect({parent:b,name:'B'}),{[k]:'fill'}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>{const [a,b]=q.s(c.b).children; q.eq('A no máximo',a[d],100); q.eq('B leva a sobra',b[d],400-20-10-100)}));
 R.push(c(`${nome} mínima com "preencher" em espaço apertado`,'-','control',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',w:200,h:200,flex:{dir:row?'row':'column',gap:10,pad:10,align:'start',h:'fix',v:'fix'}}); q.rect({parent:b,name:'A',w:150,h:150}); q.item(q.rect({parent:b,name:'B'}),{[k]:'fill',['min'+W]:100}); await q.settle(); return {page:p.id,b:b.id}},
  async(q,c)=>q.eq('B no mínimo',q.s(c.b).children[1][d],100)));
 R.push(c(`${nome} mínima com "ajustar ao conteúdo" é respeitada`,'upstream 13053 / Figma min/max','probe',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir:row?'row':'column',gap:10,pad:10,align:'start'}}); const x=q.button({parent:b,label:'Ok'}); q.rect({parent:b,name:'Depois'}); q.item(x,{['min'+W]:200}); await q.settle(); return {page:p.id,b:b.id,x:x.id}},
  async(q,c)=>{q.eq('botão no mínimo',q.s(c.x)[d],200); q.eq('caixa conta o mínimo',q.size(c.b)[i],200+10+20+20); q.eq('continua "ajustar"',L(q.s(c.x))[row?'horizontalSizing':'verticalSizing'],'auto')}));
 R.push(c(`${nome} máxima com "ajustar ao conteúdo" é respeitada`,'upstream 13053 / Figma min/max','probe',
  async q=>{const p=await q.newPage(); const b=q.board({name:'Caixa',flex:{dir:row?'row':'column',gap:10,pad:10,align:'start'}}); const x=q.board({name:'Peca',parent:b,flex:{dir:row?'row':'column',pad:10}}); q.rect({parent:x,w:150,h:150}); q.item(x,{['max'+W]:80}); await q.settle(); return {page:p.id,b:b.id,x:x.id}},
  async(q,c)=>{q.eq('peça no máximo',q.s(c.x)[d],80); q.eq('caixa conta o máximo',q.size(c.b)[i],100)}));
}
const raiz=(attr,val,tok)=>c(`${attr} na raiz do principal${tok?' por token':''} chega nas cópias`,'auditoria 9 (código diz que é intencional; Figma propaga)','probe',
 async q=>{const p=await q.newPage(); const cat=q.board({name:'Catalogo',flex:{gap:10,pad:10}}); const k=q.comp('Campo',q.button({parent:cat,name:'Campo',label:'Ok'})); const t=tela(q,k); await q.settle(); if(tok){await q.tok('sizing','m',val); await q.apply(k.mainInstance(),'m',['layoutItemMinW'])} else q.item(k.mainInstance(),{[attr]:val}); await q.sync(); const novo=q.inst(k,t.s); await q.settle(); return {page:p.id,main:k.mainInstance().id,i:t.i.id,novo:novo.id}},
 async(q,c)=>{q.eq('principal',L(q.s(c.main))[attr],val); q.eq('cópia que já existia',L(q.s(c.i))[attr],val); q.eq('cópia nova',L(q.s(c.novo))[attr],val); if(tok) for(const x of ['i','novo']) q.eq('nome do token e valor andam juntos: '+x,!!q.tk(c[x],'layoutItemMinW'),L(q.s(c[x])).minWidth===val); q.valid()});
R.push(raiz('minWidth',200),raiz('minWidth',200,true));
R.push(c('min/máx num filho interno do principal chega na cópia','-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Barra',w:300,flex:{gap:10,pad:10,h:'fix'}}); const f=q.rect({parent:b,name:'Campo'}); q.item(f,{h:'fill'}); q.item(q.rect({parent:b,name:'Resto'}),{h:'fill'}); const k=q.comp('Barra',b); const t=tela(q,k); await q.settle(); q.item(f,{maxWidth:60}); await q.sync(); return {page:p.id,i:t.i.id}},
 async(q,c)=>{const [a,b]=q.s(c.i).children; q.eq('máximo',L(a).maxWidth,60); q.eq('largura',a.width,60); q.eq('resto',b.width,300-20-10-60); q.valid()}));
}

// ==================== E: quebra de linha
{const c=G('E');
const chips=(q,b,n,o={})=>{for(let i=0;i<n;i++){const r=q.rect({parent:b,name:'Chip'+i,w:60,h:24}); if(o.item) q.item(r,o.item)}};
const linhas=(b,k='y')=>{const m={}; for(const x of flow(b)){const y=Math.round(x[k]); (m[y]=m[y]||[]).push(x)} return Object.keys(m).map(Number).sort((a,b)=>a-b).map(y=>m[y])};
const W={gap:[6,8],pad:10,align:'start',wrap:1};
R.push(c('linha com quebra: 5 peças em 200 px = 3 + 2, altura se ajusta','-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Tags',w:220,h:30,flex:{...W,h:'fix'}}); chips(q,b,5); await q.settle(); return {page:p.id,b:b.id}},
 async(q,c)=>{const b=q.s(c.b); q.eq('peças por linha',linhas(b).map(l=>l.length),[3,2]); q.eq('altura',b.height,20+24*2+6); q.eq('distância na linha',linhas(b)[0][1].x-linhas(b)[0][0].x,68)}));
R.push(c('coluna com quebra: 4 peças em 100 px = 3 + 1, largura se ajusta','-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Tags',w:50,h:120,flex:{...W,dir:'column',v:'fix'}}); chips(q,b,4); await q.settle(); return {page:p.id,b:b.id}},
 async(q,c)=>{const b=q.s(c.b); q.eq('peças por coluna',linhas(b,'x').map(l=>l.length),[3,1]); q.eq('largura',b.width,20+60*2+8); q.eq('altura não muda',b.height,120)}));
R.push(c('quebra com filhos "preencher" de largura mínima 90','upstream 13053','probe',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Cartoes',w:220,h:30,flex:{...W,h:'fix'}}); chips(q,b,3,{item:{h:'fill',minWidth:90}}); await q.settle(); return {page:p.id,b:b.id}},
 async(q,c)=>{const l=linhas(q.s(c.b)); q.eq('peças por linha',l.map(x=>x.length),[2,1]); q.eq('dividem a linha',l[0].map(x=>r1(x.width)),[96,96]); q.eq('última ocupa a linha',l[1]&&l[1][0].width,200); q.eq('altura',q.s(c.b).height,20+48+6)}));
R.push(c('cópia com quebra estreita junto com a tela: mais linhas, mais alta, empurra o de baixo','upstream 13536','probe',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Tags',w:380,h:30,flex:{...W,h:'fix'}}); chips(q,b,5); const k=q.comp('Tags',b); const t=tela(q,k,{dir:'column',w:400,sh:'fix',item:{h:'fill'}}); await q.settle(); const antes=t.i.height; t.s.resize(240,t.s.height); q.flex(t.s,{dir:'column',gap:8,pad:10,align:'start',h:'fix'}); await q.settle(); return {page:p.id,s:t.s.id,i:t.i.id,antes}},
 async(q,c)=>{const b=q.s(c.i); q.eq('uma linha antes',c.antes,44); q.eq('peças por linha',linhas(b).map(l=>l.length),[3,2]); q.eq('altura',b.height,74); fecha(q,c.s); q.valid()}));
R.push(c('rótulo cresce no principal: a lista com quebra na cópia redistribui as linhas','upstream 13039, 13536','probe',
 async q=>{const p=await q.newPage(); const k=q.comp('Chip',q.button({name:'Chip',label:'Ok'})); const b=q.board({name:'Lista',w:300,h:30,flex:{...W,h:'fix'}}); for(let i=0;i<4;i++) q.inst(k,b); const l=q.comp('Lista',b); const t=tela(q,l,{dir:'column'}); await q.settle(); const antes=linhas(t.i).length; q.find(k.mainInstance(),'Label').characters='Rótulo longo assim'; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,antes}},
 async(q,c)=>{const b=q.s(c.i),l=linhas(b); q.eq('uma linha antes',c.antes,1); q.ok('mais de uma linha',l.length>1,l.length); q.ok('nenhuma linha passa da largura',l.every(x=>soma(x.map(mw))+8*(x.length-1)<=280.6)); q.eq('altura',b.height,20+soma(l.map(x=>Math.max(...x.map(mh))))+6*(l.length-1),1); fecha(q,c.s); q.valid()}));
}

// ==================== F: grade
{const c=G('F');
const grade=(q,o)=>{const b=q.board({name:o.name||'Grade',w:o.w||400,h:o.h||200,parent:o.parent}); const g=b.addGridLayout(),n=[g.columns.length,g.rows.length]; for(const [t,v] of o.cols) v===undefined?g.addColumn(t):g.addColumn(t,v); for(const [t,v] of o.rows) v===undefined?g.addRow(t):g.addRow(t,v); for(let i=0;i<n[0];i++) g.removeColumn(0); for(let i=0;i<n[1];i++) g.removeRow(0); g.columnGap=o.gap||0; g.rowGap=o.gap||0; if(o.sh) g.horizontalSizing=o.sh; if(o.sv) g.verticalSizing=o.sv; return b};
const cel=(q,b,x,l,co,o)=>{b.grid.appendChild(x,l,co); if(o) q.item(x,o); return x};
const F2={h:'fill',v:'fill'};
R.push(c('grade: colunas fixa 100, 1fr, 2fr; filhos preenchem as células','-','control',
 async q=>{const p=await q.newPage(); const b=grade(q,{w:400,h:200,gap:10,cols:[['fixed',100],['flex',1],['flex',2]],rows:[['fixed',50],['flex',1]]}); for(let l=1;l<=2;l++) for(let k=1;k<=3;k++) cel(q,b,q.rect({name:`${l}${k}`}),l,k,F2); await q.settle(); return {page:p.id,b:b.id}},
 async(q,c)=>{const b=q.s(c.b),z=n=>{const x=q.find(c.b,n); return [x.x-b.x,x.y-b.y,x.width,x.height].map(r1)}; q.eq('11',z('11'),[0,0,100,50]); q.eq('12',z('12'),[110,0,93.3,50]); q.eq('23',z('23'),[213.3,60,186.7,140])}));
R.push(c('grade que se ajusta com colunas automáticas = soma dos conteúdos','-','control',
 async q=>{const p=await q.newPage(); const b=grade(q,{w:100,h:100,gap:10,cols:[['auto'],['auto']],rows:[['auto']],sh:'auto',sv:'auto'}); cel(q,b,q.rect({name:'A',w:70,h:30}),1,1); cel(q,b,q.rect({name:'B',w:40,h:50}),1,2); await q.settle(); return {page:p.id,b:b.id}},
 async(q,c)=>{q.eq('tamanho',q.size(c.b),[120,50]); q.eq('B no lugar',q.find(c.b,'B').x-q.s(c.b).x,80)}));
R.push(c('redimensionar a grade refaz cópias que preenchem as células','-','control',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const b=grade(q,{w:300,gap:10,cols:[['flex',1],['flex',1]],rows:[['auto']]}); const i=[1,2].map(n=>cel(q,b,q.inst(k,undefined),1,n,{h:'fill'}).id); await q.settle(); b.resize(500,200); await q.settle(); return {page:p.id,b:b.id,i}},
 async(q,c)=>{q.eq('larguras',c.i.map(x=>r1(q.s(x).width)),[245,245]); q.eq('segunda no lugar',q.s(c.i[1]).x-q.s(c.b).x,255); q.valid()}));
for(const [dir,up] of [['row','7598'],['column','8013']]) R.push(c(`flex (${dir}) "preencher" dentro da grade acompanha a célula, com filho que também preenche`,'upstream '+up,'probe',
 async q=>{const p=await q.newPage(); const b=grade(q,{w:300,h:200,cols:[['flex',1]],rows:[['flex',1]]}); const f=q.board({name:'Flex',w:50,h:50,flex:{dir,pad:10,h:'fix',v:'fix'}}); q.item(q.rect({parent:f,name:'Dentro'}),F2); cel(q,b,f,1,1,F2); await q.settle(); const antes=q.size(f); b.resize(500,320); await q.settle(); return {page:p.id,b:b.id,f:f.id,antes}},
 async(q,c)=>{q.eq('antes',c.antes,[300,200]); q.eq('flex acompanha',q.size(c.f),[500,320]); q.eq('filho do flex',q.size(q.find(c.f,'Dentro')),[480,300])}));
R.push(c('cópia de componente (flex dentro de grade) redimensionada na tela','upstream 7598, 8013','probe',
 async q=>{const p=await q.newPage(); const b=grade(q,{w:300,h:100,cols:[['flex',1],['flex',1]],rows:[['flex',1]]}); for(const n of [1,2]){const f=q.board({name:'Flex'+n,w:50,h:50,flex:{pad:10,h:'fix',v:'fix'}}); q.item(q.rect({parent:f,name:'Dentro'+n}),F2); cel(q,b,f,1,n,F2)} const k=q.comp('Painel',b); const t=tela(q,k,{dir:'column',w:320,sh:'fix',item:{h:'fill'}}); await q.settle(); t.s.resize(520,t.s.height); await q.settle(); return {page:p.id,i:t.i.id}},
 async(q,c)=>{q.eq('cópia',q.s(c.i).width,500); q.eq('flex',[1,2].map(n=>r1(q.find(c.i,'Flex'+n).width)),[250,250]); q.eq('dentro',[1,2].map(n=>r1(q.find(c.i,'Dentro'+n).width)),[230,230]); q.valid()}));
const atr=(nome,o,le,quer,flex)=>c(`filho de ${flex?'flex':'grade'}: ${nome} muda no principal e chega na cópia`,flex?'par da auditoria 8':'auditoria 8',flex?'control':'probe',
 async q=>{const p=await q.newPage(); let b; const x=q.rect({name:'Peca',w:40,h:30}); if(flex){b=q.board({name:'Painel',w:300,h:100,flex:{pad:0,h:'fix',v:'fix',align:'start'}}); b.appendChild(x)} else {b=grade(q,{w:300,h:100,cols:[['flex',1],['flex',1]],rows:[['flex',1]]}); cel(q,b,x,1,1)} const k=q.comp('Painel',b); const i=q.inst(k); await q.settle(); q.item(x,o); await q.sync(); return {page:p.id,main:k.mainInstance().id,i:i.id}},
 async(q,c)=>{const a=q.find(c.main,'Peca'),b=q.find(c.i,'Peca'); q.eq('principal',le(L(a)),quer); q.eq('cópia',le(L(b)),quer); q.eq('mesma medida',q.size(b),q.size(a)); q.eq('mesmo lugar',[r1(b.x-q.s(c.i).x),r1(b.y-q.s(c.i).y)],[r1(a.x-q.s(c.main).x),r1(a.y-q.s(c.main).y)]); q.valid()});
const AT=[['largura "preencher"',{h:'fill'},l=>l.horizontalSizing,'fill'],['margens',{topMargin:12,rightMargin:12,bottomMargin:12,leftMargin:12},l=>[l.topMargin,l.leftMargin],[12,12]],['alinhamento próprio',{alignSelf:'end'},l=>l.alignSelf,'end'],['posição absoluta',{absolute:true},l=>l.absolute,true]];
for(const a of AT) R.push(atr(...a)); for(const a of AT.slice(0,2)) R.push(atr(...a,true));
R.push(c('rótulo cresce no principal: coluna automática da grade na cópia alarga e empurra a vizinha','upstream 13039 / auditoria 8','probe',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const b=grade(q,{w:100,h:60,gap:10,cols:[['auto'],['auto']],rows:[['auto']],sh:'auto',sv:'auto'}); cel(q,b,q.inst(k,undefined),1,1); cel(q,b,q.rect({name:'Vizinha',w:40,h:20}),1,2); const g=q.comp('Painel',b); const t=tela(q,g); await q.settle(); q.find(k.mainInstance(),'Label').characters=LONGO; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:k.mainInstance().id}},
 async(q,c)=>{const b=q.find(c.i,'Button'),v=q.find(c.i,'Vizinha'); q.eq('botão = principal',q.size(b),q.size(c.main)); q.eq('grade',q.s(c.i).width,b.width+10+40); q.eq('vizinha',v.x-q.s(c.i).x,b.width+10); fecha(q,c.s); q.valid()}));
R.push(c('coluna da grade muda no principal: a cópia em outra página se refaz','upstream 13536 / auditoria 7','probe',
 async q=>{const {a,nova}=await duas(q); const b=grade(q,{w:300,h:60,cols:[['fixed',100],['flex',1]],rows:[['flex',1]]}); for(const n of [1,2]) cel(q,b,q.rect({name:'C'+n}),1,n,F2); const k=q.comp('Painel',b); await q.settle(); const p=await nova(); const i=q.inst(k); await q.settle(); await q.open(a.id); k.mainInstance().grid.setColumn(0,'fixed',160); await q.syncOff(); await q.open(p.id); await q.settle(); return {page:p.id,i:i.id}},
 async(q,c)=>{q.eq('trilho',q.s(c.i).grid.columns[0].value,160); q.eq('larguras',[1,2].map(n=>q.find(c.i,'C'+n).width),[160,140]); q.valid()}));
R.push(c('principal passa de flex para grade: cópia mantém a ordem dos filhos e o arquivo continua válido','upstream 11417','probe',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Lista',flex:{dir:'column',gap:8,pad:8}}); for(const n of ['A','B','C']) q.rect({parent:b,name:n}); const k=q.comp('Lista',b); const i=q.inst(k); await q.settle(); const m=k.mainInstance(); m.flex.remove(); await q.wt(300); m.addGridLayout(); await q.sync(); return {page:p.id,main:m.id,i:i.id}},
 async(q,c)=>{q.eq('cópia é grade',!!q.s(c.i).grid,true); q.eq('mesma ordem',q.kids(c.i),q.kids(c.main)); q.eq('mesmos lugares',['A','B','C'].map(n=>[r1(q.find(c.i,n).x-q.s(c.i).x),r1(q.find(c.i,n).y-q.s(c.i).y)]),['A','B','C'].map(n=>[r1(q.find(c.main,n).x-q.s(c.main).x),r1(q.find(c.main,n).y-q.s(c.main).y)])); q.valid()}));
}

// ==================== H: absoluto, margens, escondido, distribuicao, borda, texto que quebra
{const c=G('H');
const comBadge=q=>{const b=q.button({label:'Ok'}); const g=q.rect({parent:b,name:'Badge',w:12,h:12,fill:'#ff0000'}); q.item(g,{absolute:true}); g.constraintsHorizontal='right'; g.constraintsVertical='top'; g.x=b.x+b.width-6; g.y=b.y-6; return b};
R.push(c('filho absoluto não conta no tamanho e segue preso à direita quando o rótulo cresce','-','probe',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',comBadge(q)); await q.settle(); const t=tela(q,k); await q.settle(); const m=k.mainInstance(),d=b=>r1(b.x+b.width-q.find(b,'Badge').x),antes=d(m); q.find(m,'Label').characters=LONGO; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:m.id,antes}},
 async(q,c)=>{const d=b=>r1(b.x+b.width-q.find(b,'Badge').x); q.eq('principal: distância da direita',d(q.s(c.main)),c.antes); q.eq('cópia: distância da direita',d(q.s(c.i)),c.antes); fecha(q,c.main,'principal'); fecha(q,c.s,'tela'); q.valid()}));
R.push(c('filho vira absoluto no principal: cópia sai do fluxo e encolhe','-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Linha',flex:{gap:10,pad:10}}); q.rect({parent:b,name:'A',w:40}); const x=q.rect({parent:b,name:'B',w:60}); const k=q.comp('Linha',b); const t=tela(q,k); await q.settle(); q.item(x,{absolute:true}); await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:b.id}},
 async(q,c)=>{q.eq('absoluto na cópia',L(q.find(c.i,'B')).absolute,true); q.eq('largura',q.s(c.i).width,60); fecha(q,c.s); q.valid()}));
for(const dir of ['row','column']) R.push(c(`margem de um filho interno (${dir}) entra na conta e chega na cópia`,'-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Linha',flex:{dir,gap:10,pad:10,align:'start'}}); q.rect({parent:b,name:'A',w:40,h:40}); const x=q.rect({parent:b,name:'B',w:40,h:40}); const k=q.comp('Linha',b); const t=tela(q,k); await q.settle(); q.item(x,{topMargin:5,rightMargin:7,bottomMargin:9,leftMargin:11}); await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:b.id}},
 async(q,c)=>{const l=L(q.find(c.i,'B')); q.eq('margens',[l.topMargin,l.rightMargin,l.bottomMargin,l.leftMargin],[5,7,9,11]); q.eq('cópia = principal',q.size(c.i),q.size(c.main)); fecha(q,c.main,'principal'); fecha(q,c.s,'tela'); q.valid()}));
const M4=['marginTop','marginRight','marginBottom','marginLeft'];
const marg=(props,outra)=>c(`token de margem (${props.length>1?'quatro lados':'só esquerda'}) muda ${outra?'com outra página aberta':'na mesma página'}: principal e cópia se refazem`,outra?'auditoria 6, 7':props.length>1?'par da auditoria 6':'armadilha margem num lado só',outra||props.length===1?'probe':'control',
 async q=>{const a=await q.newPage('base'); await q.tok('spacing','m',4); const b=q.board({name:'Linha',flex:{gap:10,pad:10,align:'start'}}); q.rect({parent:b,name:'A'}); const x=q.rect({parent:b,name:'B'}); const k=q.comp('Linha',b); await q.apply(x,'m',props); const t=tela(q,k); await q.sync(); if(outra) await q.newPage('outra'); await q.setTok('m',24); if(outra){await q.syncOff(); await q.open(a.id); await q.settle()} return {page:a.id,s:t.s.id,i:t.i.id,main:b.id}},
 async(q,c)=>{for(const [n,id] of [['principal',c.main],['cópia',c.i]]){const x=q.find(id,'B'); q.eq(n+': margem esquerda',L(x).leftMargin,24); q.eq(n+': token',q.tk(x,'marginLeft'),q.T('m'))} fecha(q,c.main,'principal'); fecha(q,c.s,'tela'); q.valid()});
R.push(marg(M4),marg(['marginLeft']),marg(M4,true));
R.push(c('margem própria (com token) na raiz da cópia não some quando o principal muda','auditoria 9','probe',
 async q=>{const p=await q.newPage(); await q.tok('spacing','m',16); const k=q.comp('Button',q.button()); const t=tela(q,k); await q.settle(); await q.apply(t.i,'m',M4); await q.sync(); k.mainInstance().fills=[{fillColor:'#aa0000',fillOpacity:1}]; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id}},
 async(q,c)=>{q.eq('cor chegou',q.fill(c.i),'#aa0000'); q.eq('margem',L(q.s(c.i)).leftMargin,16); q.eq('token da margem',q.tk(c.i,'marginLeft'),q.T('m')); fecha(q,c.s); q.valid()}));
for(const onde of ['cópia','principal']) R.push(c(`filho escondido no(a) ${onde} libera o espaço dele e do gap`,'-','control',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Button',flex:{gap:6,pad:10}}); q.rect({parent:b,name:'Icon',w:16,h:16}); q.text('Ok',{parent:b}); const k=q.comp('Button',b); const t=tela(q,k); await q.settle(); const antes=t.i.width; q.find(onde==='cópia'?t.i:b,'Icon').hidden=true; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:b.id,antes}},
 async(q,c)=>{q.eq('escondido na cópia',q.find(c.i,'Icon').hidden,true); q.eq('principal',q.find(c.main,'Icon').hidden,onde!=='cópia'); q.eq('encolheu ícone + gap',c.antes-q.s(c.i).width,22); fecha(q,c.s); q.valid()}));
R.push(c('mostrar de novo na cópia um filho escondido no principal devolve o espaço','-','probe',
 async q=>{const p=await q.newPage(); const b=q.board({name:'Button',flex:{gap:6,pad:10}}); q.rect({parent:b,name:'Icon',w:16,h:16}).hidden=true; q.text('Ok',{parent:b}); const k=q.comp('Button',b); const t=tela(q,k); await q.settle(); const antes=t.i.width; q.find(t.i,'Icon').hidden=false; await q.sync(); k.mainInstance().flex.leftPadding=20; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:b.id,antes}},
 async(q,c)=>{q.eq('visível na cópia',q.find(c.i,'Icon').hidden,false); q.eq('cresceu ícone + gap + padding',q.s(c.i).width-c.antes,32); q.eq('principal segue escondido',q.find(c.main,'Icon').hidden,true); fecha(q,c.s); q.valid()}));
R.push(c('distribuir com espaço entre: folgas iguais, também depois de um rótulo crescer','upstream 13039','control',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const b=q.board({name:'Barra',w:600,flex:{pad:10,gap:4,justify:'space-between',h:'fix'}}); for(let i=0;i<3;i++) q.inst(k,b); const bar=q.comp('Barra',b); const t=tela(q,bar); await q.settle(); q.find(q.path(t.i).children[1],'Label').characters=LONGO; await q.settle(); return {page:p.id,s:t.s.id,i:t.i.id}},
 async(q,c)=>{const b=q.s(c.i),k=b.children,f=(580-soma(k.map(x=>x.width)))/2; q.eq('primeira folga',k[1].x-k[0].x-k[0].width,f); q.eq('segunda folga',k[2].x-k[1].x-k[1].width,f); q.eq('encosta na direita',k[2].x+k[2].width,b.x+590); fecha(q,c.s); q.valid()}));
R.push(c('borda interna não muda o tamanho de quem se ajusta, nem na cópia','-','control',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button()); const t=tela(q,k); await q.settle(); const antes=q.size(t.i); k.mainInstance().strokes=[{strokeColor:'#000000',strokeOpacity:1,strokeStyle:'solid',strokeWidth:4,strokeAlignment:'inner'}]; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,main:k.mainInstance().id,antes}},
 async(q,c)=>{q.eq('borda chegou',q.stroke(c.i),['#000000',4]); q.eq('principal',q.size(c.main),c.antes); q.eq('cópia',q.size(c.i),c.antes); fecha(q,c.s); q.valid()}));
// texto que ocupa a largura e quebra em linhas
const TX='Texto comprido que precisa quebrar em varias linhas dentro do cartao para caber na largura disponivel';
const card=(q,tx)=>{const b=q.board({name:'Card',w:220,flex:{dir:'column',gap:8,pad:12,align:'start',h:'fix'}}); const t=q.text(tx,{parent:b,grow:'auto-height'}); q.item(t,{h:'fill'}); q.rect({parent:b,name:'Rodape'}); return q.comp('Card',b)};
const quebra=(rot,hint,o)=>c(rot,hint,'probe',
 async q=>{const a=await q.newPage('base'); const k=card(q,'Curto'); await q.settle(); const p=o.outra?await q.newPage('tela'):a; const t=tela(q,k,{dir:'column',w:300,sh:'fix',item:{h:'fill'}}); await q.settle(); const linha=q.find(t.i,'Label').height;
  if(o.copia) q.find(t.i,'Label').characters=TX; else {await q.open(a.id); q.find(k.mainInstance(),'Label').characters=TX} await (o.outra?q.syncOff():q.sync()); await q.open(p.id); if(o.w){t.s.resize(o.w,t.s.height); q.flex(t.s,{dir:'column',gap:8,pad:10,align:'start',h:'fix'})} await q.settle();
  const w=(o.w||300)-20-24,r=q.text(TX,{name:'Ref',fill:'#111111'}); r.x=0; r.y=1200; r.resize(w,20); r.growType='auto-height'; await q.settle(); return {page:p.id,s:t.s.id,i:t.i.id,ref:r.id,linha,w,main:k.mainInstance().id}},
 async(q,c)=>{const l=q.find(c.i,'Label'); q.eq('texto',l.characters,TX); q.eq('largura do texto',l.width,c.w); q.ok('quebrou em linhas',l.height>c.linha*1.8,[c.linha,l.height]); q.eq('altura = referência da mesma largura',l.height,q.s(c.ref).height,2); q.eq('modo do texto',l.growType,'auto-height'); fecha(q,c.s); q.valid()});
R.push(quebra('texto longo na cópia quebra em linhas, o cartão cresce e empurra o de baixo','upstream 13039, 13065',{copia:1}),quebra('texto longo no principal: cópia de outra largura quebra na largura dela','upstream 13015, 13065',{}),quebra('texto longo no principal com a cópia em outra página','upstream 13536, 13065 / auditoria 7',{outra:1}),quebra('tela estreita: o texto da cópia quebra em mais linhas','upstream 13536',{copia:1,w:200}));
R.push(c('cópia "preencher" continua preenchendo depois de editar o principal','upstream 13015','control',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const t=tela(q,k,{w:400,sh:'fix',item:{h:'fill'}}); await q.settle(); k.mainInstance().flex.leftPadding=30; await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id}},
 async(q,c)=>{q.eq('sizing',L(q.s(c.i)).horizontalSizing,'fill'); q.eq('largura',q.s(c.i).width,400-20-28); q.eq('padding',q.pads(c.i)[3],30); fecha(q,c.s); q.valid()}));
R.push(c('redefinir overrides não tira o "preencher" da raiz da cópia','upstream 5923','probe',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})); const t=tela(q,k,{w:400,sh:'fix',item:{h:'fill'}}); t.i.fills=[{fillColor:'#aa0000',fillOpacity:1}]; await q.settle(); t.i.resetOverrides(); await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id}},
 async(q,c)=>{q.eq('cor voltou',q.fill(c.i),'#3366ff'); q.eq('sizing',L(q.s(c.i)).horizontalSizing,'fill'); q.eq('largura',q.s(c.i).width,352); fecha(q,c.s); q.valid()}));
R.push(c('trocar a peça interna por outra maior refaz a tela inteira','upstream 13003','control',
 async q=>{const p=await q.newPage(); const k=q.comp('Button',q.button({label:'Ok'})),g=q.comp('Grande',q.button({name:'Grande',label:LONGO})); const b=q.board({name:'Linha',flex:{gap:8,pad:10,align:'start'}}); q.inst(k,b); q.rect({parent:b,name:'Irmao'}); const l=q.comp('Linha',b); const t=tela(q,l); await q.settle(); t.i.children[0].swapComponent(g); await q.sync(); return {page:p.id,s:t.s.id,i:t.i.id,g:g.mainInstance().id}},
 async(q,c)=>{const x=q.s(c.i).children[0]; q.eq('é a peça nova',x.component().name,'Grande'); q.eq('ficou no lugar, primeira',q.kids(c.i)[1],'Irmao'); q.eq('tamanho',q.size(x),q.size(c.g)); fecha(q,c.s); q.valid()}));
}
return R;
})()
