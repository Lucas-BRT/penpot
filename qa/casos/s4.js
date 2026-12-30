(()=>{
// S4: variantes. Etiqueta = Label (texto) + Miolo (quadro) + Marca (so ela muda entre A e B, para provar a troca)
let N=0; const id=()=>'S4-'+String(++N).padStart(2,'0');
const cor=h=>[{fillColor:h,fillOpacity:1}];
const traco=(h,w)=>[{strokeColor:h,strokeOpacity:1,strokeStyle:'solid',strokeWidth:w,strokeAlignment:'inner'}];
const CINZA='#888888',LARANJA='#ff8800';
const tenta=async f=>{try{await f(); return 'aceitou'}catch(e){return 'recusou: '+String((e&&e.message)||e).slice(0,160)}};
const comp=(q,x)=>q.s(x).component();
const cid=(q,x)=>{const c=comp(q,x); return c?c.id:null};
const heads=(q,x)=>{const r=[],i=q.s(x).id; q.walk(q.s(x),s=>{if(s.id!==i&&s.isComponentHead()) r.push(cid(q,s))}); return r}; // componentes aninhados, em ordem
const etiqueta=(q,o={})=>{const b=q.board({name:'Etiqueta',fill:o.fill||'#3366ff',radius:6,stroke:'#000000',sw:1,flex:{gap:4,pad:[6,12,6,12],h:o.fixo?'fix':'auto'}});
 if(o.antes) q.rect({parent:b,name:'Extra',w:6,h:6});
 q.text(o.txt||'Texto',{parent:b,name:o.nLabel||'Label',fill:'#111111',size:o.tam||14}); if(o.dois) q.text('Texto',{parent:b,name:'Label',fill:'#111111'});
 q.board({parent:b,name:'Miolo',w:30,h:20,fill:'#dddddd',stroke:'#000000',sw:1,radius:2}); q.rect({parent:b,name:'Marca',w:8,h:8,fill:o.marca||CINZA});
 if(o.icone) q.inst(o.icone,b).name=o.nIcone||'Icone'; if(o.fixo) b.resize(300,40); return b};
const icone=(q,n,c)=>{const b=q.board({name:n,w:16,h:16,fill:null}); q.rect({parent:b,name:'Forma',w:10,h:10,fill:c}); return q.comp(n,b)};
const AB=(q,a={},b={},nome)=>q.variants(nome||'Etiqueta',['Estado'],[[['A'],etiqueta(q,a)],[['B'],etiqueta(q,{marca:LARANJA,...b})]]);
const estado=(q,x)=>{const c=comp(q,x); return c&&c.variantProps&&c.variantProps.Estado};
const virouB=(q,x)=>{q.eq('agora e a variante B',estado(q,x),'B'); q.eq('desenho da B (Marca)',q.fill(q.path(x,'Marca')),LARANJA)};
const trocar=async(q,x,v,pos=0)=>{q.s(x).switchVariant(pos,v); await q.settle(1200)};
// caso padrao: override na copia da A, troca para B, override continua
const caso=(title,hint,o)=>({id:id(),title,hint,kind:o.kind||'probe',
 steps:[async q=>{const p=await q.newPage(); if(o.antes) await o.antes(q); const v=await AB(q,o.a,o.b); if(o.main) for(const m of Object.values(v.main)) await o.main(q,m); const i=q.inst(comp(q,v.main.A)); await q.settle();
  const al=()=>o.alvo?q.path(i,o.alvo):q.s(i.id); await o.over(q,al()); await q.settle(); const antes=o.get(q,al()); await trocar(q,i,'B'); if(o.depois) await o.depois(q,v,i); return {page:p.id,v,copy:i.id,antes}}],
 check:async(q,c)=>{const x=()=>o.alvo?q.path(c.copy,o.alvo):q.s(c.copy); q.eq('override existia antes da troca',c.antes,o.want); virouB(q,c.copy); q.eq('override mantido',o.get(q,x()),o.want); if(o.mais) o.mais(q,c,x()); q.note('marcas',q.touched(x().id)); q.valid()}});
const tk=(tipo,n,val,props,get,want)=>({antes:q=>q.tok(tipo,n,val),over:(q,s)=>q.apply(s,n,props),get,want,mais:(q,c,x)=>q.eq('token do override mantido',q.tk(x,props[0]),q.T(n))});
const cheio=(q,s)=>q.fill(s), tamF=(q,s)=>s.fontSize, raio=(q,s)=>s.borderRadius;
const txt={alvo:'Label'}, mio={alvo:'Miolo'};
const simples=(title,hint,kind,step,check)=>({id:id(),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
const base=async(q,a,b)=>{const p=await q.newPage(),v=await AB(q,a,b),i=q.inst(comp(q,v.main.A)); await q.settle(); return {page:p.id,v,copy:i.id}};
const fila=(q,...cs)=>{const b=q.board({name:'Fila',flex:{gap:8,pad:8}}); for(const c of cs) typeof c==='string'?q.rect({parent:b,name:c}):q.inst(c,b).name='Peca'; return b};
const lig=(q,c)=>{q.eq('copia continua ligada a A',cid(q,c.copy),cid(q,c.v.main.A)); q.eq('desenho da copia intacto',[q.path(c.copy,'Label').characters,q.fill(q.path(c.copy,'Marca'))],['Texto',CINZA])};

return [
// ---- texto
caso('texto trocado na copia fica ao mudar de variante','upstream 12284 / forma direta',{kind:'control',...txt,over:(q,s)=>{s.characters='Comprar'},get:(q,s)=>s.characters,want:'Comprar'}),
caso('cor do texto (valor cru) fica ao mudar de variante','auditoria 3',{...txt,over:(q,s)=>{s.fills=cor('#ff0000')},get:cheio,want:'#ff0000'}),
caso('cor do texto (token) fica ao mudar de variante','auditoria 3',{...txt,...tk('color','c','#ff0000',['fill'],cheio,'#ff0000')}),
caso('cor crua na copia, texto do principal com token','auditoria 3',{...txt,antes:q=>q.tok('color','m','#111111'),main:(q,m)=>q.apply(q.path(m,'Label'),'m',['fill']),over:(q,s)=>{s.fills=cor('#ff0000')},get:cheio,want:'#ff0000',mais:(q,c,x)=>q.eq('nao volta a usar o token do principal',q.tk(x,'fill')??null,null)}),
caso('cor por outro token na copia, texto do principal com token','auditoria 3',{...txt,antes:async q=>{await q.tok('color','m','#111111'); await q.tok('color','c','#ff0000')},main:(q,m)=>q.apply(q.path(m,'Label'),'m',['fill']),over:(q,s)=>q.apply(s,'c',['fill']),get:cheio,want:'#ff0000',mais:(q,c,x)=>q.eq('token da copia mantido',q.tk(x,'fill'),q.T('c'))}),
caso('depois da troca, mudar o token do principal nao apaga a cor da copia','auditoria 3 e 4',{...txt,antes:q=>q.tok('color','m','#111111'),main:(q,m)=>q.apply(q.path(m,'Label'),'m',['fill']),over:(q,s)=>{s.fills=cor('#ff0000')},depois:q=>q.setTok('m','#00ffff'),get:cheio,want:'#ff0000',mais:(q,c)=>q.eq('controle: principal mudou',q.fill(q.path(c.v.main.B,'Label')),'#00ffff')}),
caso('tamanho da fonte (cru) fica, variantes com tamanho igual','upstream 13909',{...txt,over:(q,s)=>{s.fontSize='28'},get:tamF,want:'28'}),
caso('tamanho da fonte fica, variantes com tamanhos diferentes (receita da 13909)','upstream 13909 (esperado segundo a issue)',{...txt,a:{tam:20},over:(q,s)=>{s.fontSize='28'},get:tamF,want:'28'}),
caso('texto e tamanho trocados juntos ficam','upstream 13909',{...txt,over:(q,s)=>{s.characters='Comprar'; s.fontSize='28'},get:(q,s)=>[s.characters,s.fontSize],want:['Comprar','28']}),
caso('tamanho da fonte (token) fica ao mudar de variante','auditoria 3 / upstream 13909',{...txt,...tk('fontSizes','f','28',['fontSize'],tamF,'28')}),
caso('tamanho cru na copia, principal com token de fonte','auditoria 3 / upstream 13909',{...txt,antes:q=>q.tok('fontSizes','m','14'),main:(q,m)=>q.apply(q.path(m,'Label'),'m',['fontSize']),over:(q,s)=>{s.fontSize='28'},get:tamF,want:'28',mais:(q,c,x)=>q.eq('nao volta a usar o token do principal',q.tk(x,'fontSize')??null,null)}),
caso('estilo de texto da biblioteca aplicado na copia fica','auditoria 3',{...txt,over:(q,s)=>{const t=q.L.createTypography(); t.name='Titulo '+q.ID; t.fontSize='28'; s.applyTypography(t)},get:tamF,want:'28'}),
caso('token de tipografia aplicado na copia fica','auditoria 1 e 3',{...txt,...tk('typography','t','',['typography'],tamF,'28'),antes:async q=>{q.set().addToken({type:'typography',name:q.T('t'),value:{fontSizes:'28',lineHeight:'1.2'}}); await q.wt(150)}}),
caso('sublinhado por token na copia fica','auditoria 1 e 2',{...txt,...tk('textDecoration','d','underline',['textDecoration'],(q,s)=>s.textDecoration,'underline')}),
// ---- quadro interno
caso('preenchimento (cru) de peca interna fica','controle',{kind:'control',...mio,over:(q,s)=>{s.fills=cor('#ff0000')},get:cheio,want:'#ff0000'}),
caso('preenchimento (token) de peca interna fica','auditoria 3 (par nao texto)',{...mio,...tk('color','c','#ff0000',['fill'],cheio,'#ff0000')}),
caso('borda (crua) de peca interna fica','-',{...mio,over:(q,s)=>{s.strokes=traco('#ff0000',3)},get:(q,s)=>q.stroke(s),want:['#ff0000',3]}),
caso('cor de borda (token) de peca interna fica','-',{...mio,...tk('color','c','#ff0000',['strokeColor'],(q,s)=>q.stroke(s)[0],'#ff0000')}),
caso('raio (cru) de peca interna fica','-',{...mio,over:(q,s)=>{s.borderRadius=9},get:raio,want:9}),
caso('raio (token) de peca interna fica','-',{...mio,...tk('borderRadius','r','9',['borderRadiusTopLeft','borderRadiusTopRight','borderRadiusBottomRight','borderRadiusBottomLeft'],raio,9)}),
caso('opacidade de peca interna fica','-',{...mio,over:(q,s)=>{s.opacity=0.4},get:(q,s)=>(+s.opacity).toFixed(2),want:'0.40'}),
caso('tamanho de peca interna fica','-',{...mio,over:(q,s)=>s.resize(50,34),get:(q,s)=>q.size(s),want:[50,34]}),
caso('peca interna escondida continua escondida','-',{...mio,over:(q,s)=>{s.hidden=true},get:(q,s)=>s.hidden,want:true}),
caso('espelhamento de peca interna fica','upstream 13911',{...mio,over:(q,s)=>{s.flipX=true},get:(q,s)=>s.flipX,want:true}),
caso('peca interna em "preencher" continua preenchendo','auditoria 10',{...mio,a:{fixo:1},b:{fixo:1},over:(q,s)=>{q.item(s,{h:'fill'})},get:(q,s)=>[s.layoutChild.horizontalSizing,s.width>100],want:['fill',true]}),
caso('margem de peca interna fica','auditoria 10',{...mio,over:(q,s)=>{q.item(s,{leftMargin:10})},get:(q,s)=>s.layoutChild.leftMargin,want:10}),
caso('peca interna em posicao absoluta continua absoluta','auditoria 10',{...mio,over:(q,s)=>{q.item(s,{absolute:true})},get:(q,s)=>s.layoutChild.absolute,want:true}),
// ---- raiz da copia
caso('preenchimento (cru) da raiz fica','controle',{kind:'control',over:(q,s)=>{s.fills=cor('#ff0000')},get:cheio,want:'#ff0000'}),
caso('preenchimento (token) da raiz fica','-',tk('color','c','#ff0000',['fill'],cheio,'#ff0000')),
caso('padding (cru) da raiz fica','-',{over:(q,s)=>{s.flex.leftPadding=40},get:(q,s)=>q.pads(s),want:[6,12,6,40]}),
caso('padding (token) da raiz fica','auditoria 1',tk('spacing','p','40',['paddingTop','paddingRight','paddingBottom','paddingLeft'],(q,s)=>q.pads(s),[40,40,40,40])),
caso('gap (cru) da raiz fica','-',{over:(q,s)=>{s.flex.columnGap=20},get:(q,s)=>q.gaps(s)[1],want:20}),
caso('gap (token) da raiz fica','auditoria 1',tk('spacing','g','20',['columnGap'],(q,s)=>q.gaps(s)[1],20)),
caso('tamanho da raiz fica','-',{over:(q,s)=>s.resize(260,64),get:(q,s)=>q.size(s),want:[260,64]}),
caso('espelhamento da copia inteira fica','upstream 13911',{over:(q,s)=>{s.flipX=true},get:(q,s)=>s.flipX,want:true}),
caso('copia aumentada em 2x (tamanho, borda e raio) mantem as proporcoes','upstream 7474 (aproximado: sem a ferramenta de escala)',{a:{fixo:1},b:{fixo:1},over:(q,s)=>{s.resize(600,80); s.strokes=traco('#000000',2); s.borderRadius=12},get:(q,s)=>[q.size(s),q.stroke(s)[1],s.borderRadius],want:[[600,80],2,12]}),
simples('controle: quando a propriedade difere entre variantes, vale a da nova variante','comentario em update-attrs-on-switch','control',
 async q=>{const x=await base(q,{},{fill:'#00aa00'}); q.s(x.copy).fills=cor('#ff0000'); await q.settle(); await trocar(q,x.copy,'B'); return x},
 async(q,c)=>{virouB(q,c.copy); q.eq('cor da variante B',q.fill(c.copy),'#00aa00'); q.valid()}),
simples('ida e volta entre variantes mantem o texto da copia','upstream 12284','probe',
 async q=>{const x=await base(q); q.path(x.copy,'Label').characters='Comprar'; await q.settle(); await trocar(q,x.copy,'B'); await trocar(q,x.copy,'A'); return x},
 async(q,c)=>{q.eq('de volta a A',estado(q,c.copy),'A'); q.eq('texto',q.path(c.copy,'Label').characters,'Comprar'); q.valid()}),
// ---- icone aninhado trocado e nomes de camada
...[['com o mesmo nome de camada','Icone',true],['com nome de camada diferente nas variantes','icone',false]].map(([t,n,fica])=>simples('icone aninhado trocado, '+t,fica?'controle do 11':'auditoria 11','probe',
 async q=>{const p=await q.newPage(),I=icone(q,'IconA','#111111'),J=icone(q,'IconC','#cc00cc'),v=await AB(q,{icone:I},{icone:I,nIcone:n}),i=q.inst(comp(q,v.main.A)); await q.settle(); q.path(i,'Icone').swapComponent(J); await q.settle(1000); const antes=heads(q,i); await trocar(q,i,'B'); return {page:p.id,v,copy:i.id,I:I.id,J:J.id,antes}},
 async(q,c)=>{q.eq('trocado antes',c.antes,[c.J]); virouB(q,c.copy); const h=heads(q,c.copy); q.eq('ha um icone, nem some nem duplica',h.length,1); if(fica) q.eq('icone escolhido mantido',h,[c.J]); else q.note('icone final e o escolhido?',h[0]===c.J); q.valid()})),
simples('texto trocado, camada com outro nome na variante nova','auditoria 11 (como no Figma: volta ao texto da variante)','probe',
 async q=>{const x=await base(q,{},{nLabel:'Rotulo'}); q.path(x.copy,'Label').characters='Comprar'; await q.settle(); await trocar(q,x.copy,'B'); return x},
 async(q,c)=>{virouB(q,c.copy); q.eq('camadas da B',q.kids(c.copy),['Rotulo','Miolo','Marca']); q.eq('texto da B',q.path(c.copy,'Rotulo').characters,'Texto'); q.valid()}),
simples('duas camadas com o mesmo nome: override da segunda fica na segunda','auditoria 11','probe',
 async q=>{const x=await base(q,{dois:1},{dois:1}); q.s(x.copy).children[1].characters='Comprar'; await q.settle(); await trocar(q,x.copy,'B'); return x},
 async(q,c)=>{virouB(q,c.copy); q.eq('textos em ordem',q.s(c.copy).children.slice(0,2).map(t=>t.characters),['Texto','Comprar']); q.valid()}),
simples('variante nova tem camada a mais antes do texto','auditoria 11','probe',
 async q=>{const x=await base(q,{},{antes:1}); q.path(x.copy,'Label').characters='Comprar'; await q.settle(); await trocar(q,x.copy,'B'); return x},
 async(q,c)=>{virouB(q,c.copy); q.eq('camadas',q.kids(c.copy),['Extra','Label','Miolo','Marca']); q.eq('texto',q.path(c.copy,'Label').characters,'Comprar'); q.valid()}),
// ---- variantes aninhadas
...[['dentro de um componente comum',false],['dentro de um componente com variantes',true]].map(([t,vv])=>simples('troca da variante interna mantem o texto, '+t,'upstream 12284','probe',
 async q=>{const p=await q.newPage(),v=await AB(q),A=comp(q,v.main.A); let M; if(vv){const o=await q.variants('Fila',['Tam'],[[['P'],fila(q,'X',A)],[['G'],fila(q,'X',A)]]); M=comp(q,o.main.P)} else M=q.comp('Fila',fila(q,'X',A));
  const i=q.inst(M); await q.settle(); const n=q.path(i,'Peca').id; q.path(n,'Label').characters='Comprar'; await q.settle(); await trocar(q,n,'B'); return {page:p.id,v,copy:i.id,n}},
 async(q,c)=>{virouB(q,c.n); q.eq('texto',q.path(c.n,'Label').characters,'Comprar'); q.eq('ordem na fila',q.s(c.copy).children.map(x=>x.id).indexOf(c.n),1); q.valid()})),
...[['mantem a variante escolhida na peca interna',async(q,n)=>{await trocar(q,n,'B')},(q,n)=>q.eq('interna continua B',estado(q,n),'B')],['mantem o texto da peca interna',async(q,n)=>{q.path(n,'Label').characters='Comprar'; await q.settle()},(q,n)=>q.eq('texto',q.path(n,'Label').characters,'Comprar')]].map(([t,f,ver])=>simples('troca da variante externa '+t,'upstream 13933, 12284','probe',
 async q=>{const p=await q.newPage(),v=await AB(q),A=comp(q,v.main.A),P=fila(q,'X',A),G=fila(q,'X',A); G.fills=cor('#ffee00'); const o=await q.variants('Fila',['Tam'],[[['P'],P],[['G'],G]]),i=q.inst(comp(q,o.main.P)); await q.settle(); await f(q,q.path(i,'Peca').id); await trocar(q,i,'G'); return {page:p.id,v,o,copy:i.id}},
 async(q,c)=>{q.eq('externa agora e G',[comp(q,c.copy).variantProps.Tam,q.fill(c.copy)],['G','#ffee00']); const n=q.s(c.copy).children[1]; q.eq('peca interna existe',q.s(c.copy).children.length,2); ver(q,n.id); q.valid()})),
...[['a do meio mantem a escolha da mais interna','meio'],['a mais interna muda sozinha','dentro']].map(([t,qual])=>simples('3 niveis de variantes: trocar '+t,'upstream 13933','probe',
 async q=>{const p=await q.newPage(),v=await AB(q),A=comp(q,v.main.A),P=fila(q,'X',A),G=fila(q,'X',A); G.fills=cor('#ffee00'); const o=await q.variants('Fila',['Tam'],[[['P'],P],[['G'],G]]); const tela=q.comp('Tela',fila(q,'Y',comp(q,o.main.P))),i=q.inst(tela); await q.settle(); const m=q.path(i,'Peca').id; await trocar(q,q.path(m,'Peca').id,'B'); if(qual==='meio') await trocar(q,m,'G'); return {page:p.id,v,o,copy:i.id,m}},
 async(q,c)=>{q.eq('variante do meio',comp(q,c.m).variantProps.Tam,qual==='meio'?'G':'P'); virouB(q,q.s(c.m).children[1]); q.eq('principal da Tela intacto',estado(q,q.s(c.o.main.P).children[1]),'A'); q.valid()})),
simples('trocar a variante aninhada na copia nao arrasta a troca e a cor feitas no principal','upstream 13933 (receita exata)','probe',
 async q=>{const p=await q.newPage(),I=icone(q,'IconA','#111111'),J=icone(q,'Aba','#cc00cc'),v=await AB(q,{icone:I},{icone:I}),X=q.comp('Painel',fila(q,'X',comp(q,v.main.A))); const pe=q.path(X.mainInstance(),'Peca'),ic=q.path(pe,'Icone').id; q.s(ic).swapComponent(J); await q.settle(1000); q.s(ic).fills=cor('#00ff00'); await q.sync(); const i=q.inst(X); await q.settle(); const n=q.path(i,'Peca').id; await trocar(q,n,'B'); return {page:p.id,v,copy:i.id,n,I:I.id}},
 async(q,c)=>{virouB(q,c.n); q.eq('icone da B como definido',heads(q,c.n),[c.I]); q.ok('sem o verde do principal',q.fill(q.s(c.n).children.find(x=>x.isComponentHead()))!=='#00ff00'); q.valid()}),
simples('principal troca a variante da peca interna: copia acompanha e mantem o texto dela','upstream 8266','probe',
 async q=>{const p=await q.newPage(),v=await AB(q),X=q.comp('Fila',fila(q,'X',comp(q,v.main.A))),i=q.inst(X); await q.settle(); const n=q.path(i,'Peca').id; q.path(n,'Label').characters='Comprar'; await q.settle(); await trocar(q,q.path(X.mainInstance(),'Peca').id,'B'); await q.sync(); return {page:p.id,v,copy:i.id}},
 async(q,c)=>{const n=q.s(c.copy).children[1]; virouB(q,n); q.eq('texto da copia',q.path(n,'Label').characters,'Comprar'); q.valid()}),
// ---- cascata
simples('controle: mudar a B depois da troca chega na copia','controle','control',
 async q=>{const x=await base(q); await trocar(q,x.copy,'B'); q.path(x.v.main.B,'Miolo').fills=cor('#00ff00'); await q.sync(); return x},
 async(q,c)=>{virouB(q,c.copy); q.eq('Miolo',q.fill(q.path(c.copy,'Miolo')),'#00ff00'); q.eq('sem override',q.touched(q.path(c.copy,'Miolo').id),[]); q.valid()}),
simples('controle: editar a A nao muda a B nem as copias da B','controle','control',
 async q=>{const x=await base(q),j=q.inst(comp(q,x.v.main.B)); await q.settle(); q.path(x.v.main.A,'Miolo').fills=cor('#00ff00'); await q.sync(); return {...x,cb:j.id}},
 async(q,c)=>{q.eq('copia da A',q.fill(q.path(c.copy,'Miolo')),'#00ff00'); q.eq('B e copia da B',[c.v.main.B,c.cb].map(x=>q.fill(q.path(x,'Miolo'))),['#dddddd','#dddddd']); q.valid()}),
...[['na mesma pagina',0],['em outra pagina',1]].map(([t,fora])=>simples('peca base dentro de todas as variantes muda em todas, '+t,'controle / cascata',fora?'probe':'control',
 async q=>{const p=await q.newPage(),I=icone(q,'IconA','#111111'); let p2; if(fora) p2=await q.newPage('uso'); const v=await AB(q,{icone:I},{icone:I}),a=q.inst(comp(q,v.main.A)),b=q.inst(comp(q,v.main.B)); await q.settle(); if(fora) await q.open(p); q.path(I.mainInstance(),'Forma').fills=cor('#ff0000'); await(fora?q.syncOff():q.sync()); return {page:(p2||p).id,todas:[v.main.A,v.main.B,a.id,b.id]}},
 async(q,c)=>{q.eq('A, B, copia A, copia B',c.todas.map(x=>q.fill(q.path(x,'Icone','Forma'))),Array(4).fill('#ff0000')); q.valid()})),
simples('troca em copia de outra pagina mantem o texto','upstream 12284 / outra pagina','probe',
 async q=>{const p=await q.newPage(),v=await AB(q),p2=await q.newPage('uso'),i=q.inst(comp(q,v.main.A)); await q.settle(); q.path(i,'Label').characters='Comprar'; await q.settle(); await trocar(q,i,'B'); return {page:p2.id,p:p.id,v,copy:i.id}},
 async(q,c)=>{virouB(q,c.copy); q.eq('texto',q.path(c.copy,'Label').characters,'Comprar'); q.valid()}),
simples('controle: troca mantem lugar na fila, "preencher" e o mesmo id','upstream 13409 (id trocado)','control',
 async q=>{const p=await q.newPage(),v=await AB(q),f=q.board({name:'Fila',w:500,flex:{gap:8,h:'fix'}}); q.rect({parent:f,name:'X'}); const i=q.inst(comp(q,v.main.A),f); q.rect({parent:f,name:'Z'}); q.item(i,{h:'fill'}); await q.settle(); const larg=i.width; await trocar(q,i,'B'); return {page:p.id,v,f:f.id,copy:i.id,larg}},
 async(q,c)=>{q.ok('id da copia mantido',q.s(c.copy)); const n=q.s(c.f).children[1]; virouB(q,n); q.eq('largura',n.width,c.larg); q.eq('preencher',n.layoutChild.horizontalSizing,'fill'); q.valid()}),
// ---- propriedades
simples('controle: duas propriedades, trocar uma mantem a outra','controle','control',
 async q=>{const p=await q.newPage(),L=[['A','P'],['A','G'],['B','P'],['B','G']],v=await q.variants('Etiqueta',['Estado','Tam'],L.map(x=>[x,etiqueta(q,{marca:x[0]==='B'?LARANJA:CINZA})])),i=q.inst(comp(q,v.main['A/G'])); await q.settle(); await trocar(q,i,'B'); return {page:p.id,v,copy:i.id}},
 async(q,c)=>{q.eq('B/G',cid(q,c.copy),cid(q,c.v.main['B/G'])); q.valid()}),
simples('nova variante com copias em uso','-','probe',
 async q=>{const x=await base(q); q.s(x.v.box).variants.addVariant(); await q.sync(); return x},
 async(q,c)=>{const V=q.s(c.v.box).variants,vals=V.currentValues('Estado'); q.eq('3 variantes',V.variantComponents().length,3); q.eq('valores sem repetir',vals.length,3); lig(q,c); q.valid()}),
simples('renomear a propriedade com copias em uso','upstream 13245','probe',
 async q=>{const x=await base(q); q.s(x.v.box).variants.renameProperty(0,'Situacao'); await q.sync(); await trocar(q,x.copy,'B'); return x},
 async(q,c)=>{q.eq('nome novo',q.s(c.v.box).variants.properties,['Situacao']); q.eq('troca ainda funciona',comp(q,c.copy).variantProps.Situacao,'B'); q.valid()}),
simples('renomear o valor da variante em uso','upstream 13245','probe',
 async q=>{const x=await base(q); comp(q,x.v.main.A).setVariantProperty(0,'Ativo'); await q.sync(); return x},
 async(q,c)=>{q.eq('valor novo visto na copia',estado(q,c.copy),'Ativo'); lig(q,c); q.valid()}),
simples('renomear o conjunto de variantes com copias em uso','upstream 13245','probe',
 async q=>{const x=await base(q); comp(q,x.v.main.A).name='Selo'; await q.sync(); return x},
 async(q,c)=>{q.eq('nomes',[c.v.box,c.v.main.A,c.v.main.B].map(x=>q.s(x).name),['Selo','Selo','Selo']); lig(q,c); q.valid()}),
simples('valor repetido em duas variantes: arquivo continua valido e a copia ligada','upstream 13640','probe',
 async q=>{const x=await base(q); comp(q,x.v.main.B).setVariantProperty(0,'A'); await q.sync(); return x},
 async(q,c)=>{lig(q,c); q.note('valores',[c.v.main.A,c.v.main.B].map(x=>estado(q,x))); q.valid()}),
simples('nome de camada fora do formato propriedade=valor avisa erro','upstream 13640 (receita: nome solto)','probe',
 async q=>{const x=await base(q); q.s(x.v.main.B).name='A'; await q.settle(); const meio=comp(q,x.v.main.B).variantError||null; q.s(x.v.main.B).name='B'; await q.settle(); return {...x,meio}},
 async(q,c)=>{q.note('erro no meio',c.meio); q.ok('avisa erro com nome solto',comp(q,c.v.main.B).variantError); q.valid()}),
simples('controle: corrigir pelo formato propriedade=valor','upstream 13640','control',
 async q=>{const x=await base(q); q.s(x.v.main.B).name='Estado=A'; await q.settle(); q.s(x.v.main.B).name='Estado=B'; await q.settle(); return x},
 async(q,c)=>{q.eq('valor',estado(q,c.v.main.B),'B'); q.eq('sem erro',comp(q,c.v.main.B).variantError||null,null); lig(q,c); q.valid()}),
simples('remover uma propriedade com copias em uso','-','probe',
 async q=>{const p=await q.newPage(),L=[['A','P'],['A','G'],['B','P']],v=await q.variants('Etiqueta',['Estado','Tam'],L.map(x=>[x,etiqueta(q,{marca:x[1]==='G'?LARANJA:CINZA})])),i=q.inst(comp(q,v.main['A/G'])); await q.settle(); q.s(v.box).variants.removeProperty(1); await q.sync(); return {page:p.id,v,copy:i.id}},
 async(q,c)=>{const V=q.s(c.v.box).variants,vals=V.variantComponents().map(x=>x.variantProps.Estado); q.eq('so Estado',V.properties,['Estado']); q.eq('valores sem repetir',new Set(vals).size,3); q.eq('copia ligada',cid(q,c.copy),cid(q,c.v.main['A/G'])); q.eq('desenho',q.fill(q.path(c.copy,'Marca')),LARANJA); q.valid()}),
// ---- remover, restaurar, duplicar
simples('remover a variante que a copia usa','-','probe',
 async q=>{const x=await base(q); comp(q,x.v.main.A).remove(); await q.sync(); return x},
 async(q,c)=>{q.eq('copia intacta',[q.kids(c.copy),q.fill(c.copy)],[['Label','Miolo','Marca'],'#3366ff']); q.eq('resta a B',q.s(c.v.box).variants.variantComponents().map(x=>x.variantProps.Estado),['B']); q.valid()}),
simples('restaurar a variante removida religa a copia','upstream 13727','probe',
 async q=>{const x=await base(q),A=comp(q,x.v.main.A),k=A.id; A.remove(); await q.sync(); const d=q.L.deletedComponents.find(y=>y.id===k); const achou=!!d; if(d) d.restore(); await q.sync(); const m=q.L.deletedComponents.some(y=>y.id===k)?null:comp(q,x.copy).mainInstance(); if(m){q.path(m,'Miolo').fills=cor('#00ff00'); await q.sync()} return {...x,achou,m:m&&m.id}},
 async(q,c)=>{q.ok('estava em deletedComponents',c.achou); q.ok('restaurada',c.m); q.eq('estados',q.s(c.v.box).variants.variantComponents().map(x=>x.variantProps.Estado).sort(),['A','B']); q.eq('mudanca chega na copia',q.fill(q.path(c.copy,'Miolo')),'#00ff00'); q.valid()}),
simples('duplicar o conjunto de variantes cria um conjunto independente','upstream 13245','probe',
 async q=>{const x=await base(q),d=q.s(x.v.box).clone(); await q.settle(1000); d.y=400; await q.settle(); const m=d.variants.variantComponents().find(y=>y.variantProps.Estado==='A').mainInstance(); q.path(m,'Miolo').fills=cor('#00ff00'); await q.sync(); return {...x,d:d.id,m:m.id}},
 async(q,c)=>{const ids=x=>q.s(x).variants.variantComponents().map(y=>y.id); q.eq('2 e 2, sem componentes em comum',[ids(c.v.box).length,ids(c.d).length,ids(c.d).some(x=>ids(c.v.box).includes(x))],[2,2,false]); q.eq('novo mudou',q.fill(q.path(c.m,'Miolo')),'#00ff00'); q.eq('original nao mudou',[c.v.main.A,c.copy].map(x=>q.fill(q.path(x,'Miolo'))),['#dddddd','#dddddd']); q.valid()}),
simples('controle: transformar componente em variante com copia em uso','-','control',
 async q=>{const p=await q.newPage(),C=q.comp('Etiqueta',etiqueta(q)),i=q.inst(C); await q.settle(); C.transformInVariant(); await q.sync(); q.path(C.mainInstance(),'Miolo').fills=cor('#00ff00'); await q.sync(); return {page:p.id,main:C.mainInstance().id,copy:i.id}},
 async(q,c)=>{q.ok('virou variante',comp(q,c.main).isVariant()); q.eq('2 variantes',comp(q,c.main).variants.variantComponents().length,2); q.eq('copia ligada',cid(q,c.copy),cid(q,c.main)); q.eq('mudanca chega',q.fill(q.path(c.copy,'Miolo')),'#00ff00'); q.valid()}),
simples('nova variante com o conjunto em outra pagina: cria ou avisa','auditoria 16','probe',
 async q=>{const x=await base(q),p2=await q.newPage('uso'),r=await tenta(()=>comp(q,x.v.main.A).addVariant()); await q.settle(1000); return {...x,p2:p2.id,r}},
 async(q,c)=>{const n=q.s(c.v.box).variants.variantComponents().length; q.ok('criou a terceira ou recusou com erro',n===3||c.r.startsWith('recusou'),{n,r:c.r}); q.eq('nada solto na pagina aberta',q.pg(c.p2).root.children.length,0); q.valid()}),
// ---- API
...[['com valor inexistente','Zzz',0],['com nome "Estado=B" em vez do valor','Estado=B',0],['com propriedade inexistente','B',5]].map(([t,val,pos])=>simples('switchVariant '+t+' avisa e nao muda nada','upstream 13409','probe',
 async q=>{const x=await base(q),r=await tenta(()=>q.s(x.copy).switchVariant(pos,val)); await q.settle(); return {...x,r}},
 async(q,c)=>{q.ok('erro claro',c.r.startsWith('recusou'),c.r); lig(q,c); q.valid()})),
simples('library.components lista todas as variantes','upstream 13213','probe',
 async q=>base(q),
 async(q,c)=>{const L=q.L.components.map(x=>x.id); q.eq('A e B na lista',[c.v.main.A,c.v.main.B].map(x=>L.includes(cid(q,x))),[true,true])}),
];
})()
