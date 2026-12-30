(()=>{
// S13: pistas oficiais que ainda nao tinham caso proprio
let N=0; const id=()=>'S13-'+String(++N).padStart(2,'0'); const cor=h=>[{fillColor:h,fillOpacity:1}];
const c=(title,hint,kind,step,check)=>({id:id(),title,hint,kind,steps:[step],check});
const solta=(q,n,h)=>{const b=q.board({name:n,w:40,h:20,fill:h}); return q.comp(n,b)};
const bytes=async(q,x)=>{const u=await q.s(x).export({type:'png',scale:1}); let s=0; for(let i=0;i<u.length;i++) s=(s*31+u[i])>>>0; return u.length+'-'+s};
return [
c('texto alterado na copia pela API aparece na imagem exportada','upstream 8826','probe',
 async q=>{const p=await q.newPage(),C=q.comp('Btn',q.button({label:'Aaaaaa'})),a=q.inst(C),b=q.inst(C); await q.settle(); const antes=await bytes(q,b.id); q.path(b,'Label').characters='Wwwwww'; await q.settle(1500); return {page:p.id,a:a.id,b:b.id,antes,depois:await bytes(q,b.id),igual:await bytes(q,a.id)}},
 async(q,x)=>{q.eq('texto guardado',q.path(x.b,'Label').characters,'Wwwwww'); q.eq('controle: as duas copias saiam iguais',x.igual,x.antes); q.ok('a imagem mudou',x.depois!==x.antes); q.valid()}),
c('trocar a peca mantem as restricoes postas na copia','upstream 13930','probe',
 async q=>{const p=await q.newPage(),A=solta(q,'A','#888888'),C=solta(q,'C','#ff8800'); const h=q.board({name:'Host',w:200,h:100}); const v=q.inst(A,h); v.x=h.x+150; v.y=h.y+70; const K=q.comp('Host',h),i=q.inst(K); await q.settle(); const n=i.children[0]; n.constraintsHorizontal='right'; n.constraintsVertical='bottom'; await q.settle(); const antes=[n.constraintsHorizontal,n.constraintsVertical]; n.swapComponent(C); await q.settle(1200); return {page:p.id,i:i.id,C:C.id,antes}},
 async(q,x)=>{const n=q.s(x.i).children[0]; q.eq('controle: restricoes antes',x.antes,['right','bottom']); q.eq('controle: trocou',n.component().id,x.C); q.eq('restricoes depois',[n.constraintsHorizontal,n.constraintsVertical],['right','bottom']); q.valid()}),
c('peca aninhada trocada fica no mesmo lugar, com a copia movida e girada','upstream 13003','probe',
 async q=>{const p=await q.newPage(),A=solta(q,'A','#888888'),C=solta(q,'C','#ff8800'); const h=q.board({name:'Host',w:200,h:100}); const v=q.inst(A,h); v.x=h.x+150; v.y=h.y+70; const K=q.comp('Host',h),i=q.inst(K); await q.settle(); i.x+=500; i.y+=300; await q.settle(); const r=q.inst(K); await q.settle(); r.rotate(90); await q.settle(); const L=y=>{const n=y.children[0]; return [Math.round(n.center.x-y.center.x),Math.round(n.center.y-y.center.y)]}; const antes=[L(i),L(r)]; i.children[0].swapComponent(C); r.children[0].swapComponent(C); await q.settle(1200); return {page:p.id,i:i.id,r:r.id,C:C.id,antes}},
 async(q,x)=>{const L=y=>{const n=y.children[0]; return [Math.round(n.center.x-y.center.x),Math.round(n.center.y-y.center.y)]}; q.eq('controle: trocou',[x.i,x.r].map(k=>q.s(k).children[0].component().id),[x.C,x.C]); q.eq('lugar na copia movida',L(q.s(x.i)),x.antes[0]); q.eq('lugar na copia girada',L(q.s(x.r)),x.antes[1]); q.valid()}),
c('flex em preencher dentro de grade acompanha a largura da grade','upstream 8013, 7598','probe',
 async q=>{const p=await q.newPage(),b=q.board({name:'Grade',w:300,h:100}),G=b.addGridLayout(); G.addRow('flex',1); G.addColumn('flex',1); const f=q.board({name:'Linha',flex:{pad:8,h:'fix',v:'fix'},w:60,h:40}); G.appendChild(f,1,1); q.item(f,{h:'fill'}); const t=q.rect({parent:f,name:'Dentro'}); q.item(t,{h:'fill'}); await q.settle(); const antes=[f.width,t.width]; b.resize(500,100); await q.settle(1200); return {page:p.id,f:f.id,t:t.id,antes}},
 async(q,x)=>{q.eq('controle: antes',x.antes.map(Math.round),[300,284]); q.eq('depois',[q.s(x.f).width,q.s(x.t).width].map(Math.round),[500,484]); q.valid()}),
c('ligar e desligar conjuntos em sequencia rapida termina no valor certo','upstream 13081, 13082','probe',
 async q=>{const p=await q.newPage(); await q.tok('color','c','#0000aa'); const e=q.set('escuro'); await q.tok('color','c','#aa0000',e); if(e.active) e.toggleActive(); await q.wt(500); const C=q.comp('Btn',q.button({})); await q.apply(C.mainInstance(),'c',['fill']); const L=[]; for(let i=0;i<30;i++) L.push(q.inst(C).id); await q.settle(); for(let k=0;k<5;k++){q.set('escuro').toggleActive(); await q.wt(60)} await q.settle(3000); return {page:p.id,L,m:C.mainInstance().id}},
 async(q,x)=>{const on=q.L.tokens.sets.find(s=>s.name==='escuro-'+q.ID).active, w=on?'#aa0000':'#0000aa'; q.eq('principal',q.fill(x.m),w); q.eq('copias erradas',x.L.filter(i=>q.fill(i)!==w).length,0); q.note('conjunto ligado',on); q.valid()}),
]})()
