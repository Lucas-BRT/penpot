(()=>{
// S5D (destrutivos, rodar separado): componente que acaba contendo a si mesmo. Esperado: recusa com erro e nada muda.
let N=0; const id=()=>'S5D-'+String(++N).padStart(2,'0');
const tenta=async f=>{try{await f(); return 'aceitou'}catch(e){return 'recusou: '+String((e&&e.message)||e).slice(0,160)}};
const quadro=(q,n,...cs)=>{const b=q.board({name:n,flex:{dir:'column',gap:8,pad:8}}); q.text(n,{parent:b}); for(const c of cs) q.inst(c,b); return b};
const conta=(q,x)=>{let n=0; q.walk(q.s(x),()=>n++); return n};
const cid=(q,x)=>{const c=q.s(x).component(); return c?c.id:null};
const ciclo=(q,m)=>{const k=cid(q,m),i=q.s(m).id; let r=false; q.walk(q.s(m),s=>{if(s.id!==i&&s.isComponentHead()&&cid(q,s)===k) r=true}); return r};
// monta devolve {alvos:[principais], f: tentativa}
const caso=(title,monta,o={})=>({id:id(),title,hint:o.hint||'upstream 13639',kind:o.kind||'probe',
 steps:[async q=>{const p=await q.newPage(),{alvos,f}=await monta(q); await q.settle(); const antes=alvos.map(m=>conta(q,m)),r=await tenta(f); await q.sync(); return {page:p.id,alvos:alvos.map(m=>m.id),antes,r}}],
 check:async(q,c)=>{const passa=o.kind==='control'; q.eq(passa?'aceitou':'recusou com erro',c.r.startsWith(passa?'aceitou':'recusou'),true); q.note('resposta',c.r); q.eq('ninguem contem a si mesmo',c.alvos.map(m=>ciclo(q,m)),c.alvos.map(()=>false)); const d=c.alvos.map(m=>conta(q,m)); if(passa) q.ok('entrou',d[0]>c.antes[0],d); else q.eq('numero de camadas igual',d,c.antes); q.valid()}});
return [
caso('controle: por copia de outro componente no principal',async q=>{const B=q.comp('B',quadro(q,'B')),A=q.comp('A',quadro(q,'A')),i=q.inst(B); return {alvos:[A.mainInstance(),B.mainInstance()],f:()=>A.mainInstance().appendChild(i)}},{kind:'control',hint:'controle'}),
caso('copia do proprio componente no principal (appendChild)',async q=>{const A=q.comp('A',quadro(q,'A')),i=q.inst(A); return {alvos:[A.mainInstance()],f:()=>A.mainInstance().appendChild(i)}}),
caso('copia do proprio componente no principal (insertChild)',async q=>{const A=q.comp('A',quadro(q,'A')),i=q.inst(A); return {alvos:[A.mainInstance()],f:()=>A.mainInstance().insertChild(0,i)}}),
caso('copia do proprio componente num quadro interno do principal',async q=>{const b=quadro(q,'A'),d=q.board({parent:b,name:'Dentro',w:80,h:80}),A=q.comp('A',b),i=q.inst(A); return {alvos:[A.mainInstance()],f:()=>q.path(A.mainInstance(),'Dentro').appendChild(i)}}),
caso('quadro comum que tem uma copia dentro vai para o principal dela (estrutura da issue)',async q=>{const A=q.comp('A',quadro(q,'A')),b=quadro(q,'Pagina',A); return {alvos:[A.mainInstance()],f:()=>A.mainInstance().appendChild(b)}}),
caso('grupo com copia dentro vai para o principal dela',async q=>{const A=q.comp('A',quadro(q,'A')),g=penpot.group([q.inst(A),q.rect({name:'R'})]); return {alvos:[A.mainInstance()],f:()=>A.mainInstance().appendChild(g)}}),
caso('ciclo indireto: B ja contem A, por B dentro de A',async q=>{const A=q.comp('A',quadro(q,'A')),B=q.comp('B',quadro(q,'B',A)),i=q.inst(B); return {alvos:[A.mainInstance(),B.mainInstance()],f:()=>A.mainInstance().appendChild(i)}}),
caso('ciclo indireto de 3 niveis: C contem B contem A, por C dentro de A',async q=>{const A=q.comp('A',quadro(q,'A')),B=q.comp('B',quadro(q,'B',A)),C=q.comp('C',quadro(q,'C',B)),i=q.inst(C); return {alvos:[A.mainInstance(),B.mainInstance(),C.mainInstance()],f:()=>A.mainInstance().appendChild(i)}}),
caso('troca de peca no principal pelo proprio componente',async q=>{const S=q.comp('Slot',quadro(q,'Slot')),A=q.comp('A',quadro(q,'A',S)); return {alvos:[A.mainInstance()],f:()=>A.mainInstance().children[1].swapComponent(A)}}),
caso('troca de peca no principal por quem o contem',async q=>{const S=q.comp('Slot',quadro(q,'Slot')),A=q.comp('A',quadro(q,'A',S)),B=q.comp('B',quadro(q,'B',A)); return {alvos:[A.mainInstance(),B.mainInstance()],f:()=>A.mainInstance().children[1].swapComponent(B)}}),
caso('variantes do mesmo conjunto uma dentro da outra nos dois sentidos',async q=>{const v=await q.variants('Linha',['Tam'],[[['P'],quadro(q,'Linha')],[['G'],quadro(q,'Linha')]]),P=q.s(v.main.P),G=q.s(v.main.G); P.appendChild(q.inst(G.component())); await q.settle(); const i=q.inst(P.component()); return {alvos:[G,P],f:()=>G.appendChild(i)}}),
caso('trocar a variante aninhada pela propria variante hospedeira',async q=>{const v=await q.variants('Linha',['Tam'],[[['P'],quadro(q,'Linha')],[['G'],quadro(q,'Linha')]]),P=q.s(v.main.P),G=q.s(v.main.G); P.appendChild(q.inst(G.component())); await q.settle(); return {alvos:[P,G],f:()=>P.children[1].switchVariant(0,'P')}}),
];
})()
