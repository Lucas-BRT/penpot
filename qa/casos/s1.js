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
let N=0; const caso=(title,hint,kind,step,check)=>({id:'S1-'+String(++N).padStart(3,'0'),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
// P: {k nome, alvo peça, base construtor, mut(alvo,q) mudança no principal, get(alvo,q) leitura, want, tol, cx checagem extra}
const prop=(P,n,outra,kind)=>caso(`${P.k}: ${lugar(n,outra)}`,P.hint||(outra&&P.mede?'upstream 13536':n===4?'upstream 12206':'-'),kind,
 async q=>cena(q,{n,outra,base:P.base,antes:(q,x)=>({orig:P.get(q.find(x.main,P.alvo||'Base'),q)??null}),mut:(q,x)=>P.mut(q.find(x.main,P.alvo||'Base'),q)}),
 async(q,c)=>{const a=q.s(c.main),b=q.find(c.copy,'Base'),A=P.alvo?q.find(a,P.alvo):a,B=b&&(P.alvo?q.find(b,P.alvo):b); if(!q.ok('peça existe na cópia',!!A&&!!B)) return;
  const w=P.want??P.get(A,q); q.ok('principal mudou',JSON.stringify(P.get(A,q)??null)!==JSON.stringify(c.orig),P.get(A,q)??null); q.eq('principal',P.get(A,q),w,P.tol??.05); q.eq('cópia',P.get(B,q),w,P.tol??.05);
  igual(q,a,b); if(!P.livre) abraca(q,c.copy,c.n); semOv(q,c.copy); if(P.valida) valido(q,c)});
const nomes=x=>x.children.map(c=>c.name);
const critico=[
 {k:'padding dos 4 lados',mede:1,mut:m=>poePad(m,[10,24,14,30]),get:(x,q)=>q.pads(x),want:[10,24,14,30]},
 {k:'gap entre colunas',mede:1,mut:m=>{m.flex.columnGap=20},get:(x,q)=>q.gaps(x),want:[4,20]},
 {k:'preenchimento',mut:m=>{m.fills=cor('#ff0000')},get:(x,q)=>q.fill(x),want:'#ff0000'},
 {k:'contorno (cor e espessura)',mut:m=>{m.strokes=traco({strokeColor:'#ff0000',strokeWidth:3})},get:(x,q)=>q.stroke(x),want:['#ff0000',3]},
 {k:'raio uniforme',mut:m=>{m.borderRadius=16},get:cantos,want:[16,16,16,16]},
 {k:'conteúdo do texto',mede:1,hint:'upstream 13039 / 13536',alvo:'Label',mut:t=>{t.characters='Texto bem mais comprido'},get:x=>x.characters,want:'Texto bem mais comprido'},
 {k:'tamanho de um filho',mede:1,alvo:'Ico',mut:x=>x.resize(48,32),get:rd,want:[48,32]}];
const grade=q=>{const b=q.board({name:'Base',w:200,h:80}); const g=b.addGridLayout(); while(g.rows.length<1) g.addRow('flex',1); while(g.columns.length<2) g.addColumn('flex',1); const i=q.rect({name:'Ico',w:20,h:20}); g.appendChild(i,1,1); const t=q.text('Button',{name:'Label'}); g.appendChild(t,1,2); b.resize(200,80); return b};
const outras=[
 {k:'raio de um canto só',mut:m=>{m.borderRadiusTopLeft=20},get:cantos,want:[20,6,6,6]},
 {k:'contorno: só estilo tracejado',mut:m=>{m.strokes=traco({strokeStyle:'dashed'})},get:x=>x.strokes[0].strokeStyle,want:'dashed'},
 {k:'contorno: alinhamento externo',mut:m=>{m.strokes=traco({strokeAlignment:'outer'})},get:x=>x.strokes[0].strokeAlignment,want:'outer'},
 {k:'contorno: espessura só embaixo',mut:m=>{m.strokes=traco({strokeWidthTop:0,strokeWidthRight:0,strokeWidthBottom:4,strokeWidthLeft:0})},get:x=>{const s=x.strokes[0]; return [s.strokeWidthTop,s.strokeWidthRight,s.strokeWidthBottom,s.strokeWidthLeft]},want:[0,0,4,0]},
 {k:'remover preenchimento',mut:m=>{m.fills=[]},get:x=>x.fills.length,want:0},
 {k:'gradiente e segundo preenchimento',mut:m=>{m.fills=[{fillOpacity:1,fillColorGradient:{type:'linear',startX:0,startY:0,endX:1,endY:1,width:1,stops:[{color:'#ff0000',opacity:1,offset:0},{color:'#0000ff',opacity:1,offset:1}]}},...cor('#00ff00')]},get:x=>x.fills.map(f=>f.fillColorGradient?f.fillColorGradient.stops.map(s=>s.color).join('>'):f.fillColor),want:['#ff0000>#0000ff','#00ff00']},
 {k:'opacidade',tol:.01,mut:m=>{m.opacity=.5},get:x=>x.opacity,want:.5},
 {k:'modo de mesclagem',mut:m=>{m.blendMode='multiply'},get:x=>x.blendMode,want:'multiply'},
 {k:'sombra',mut:m=>{m.shadows=[{style:'drop-shadow',offsetX:3,offsetY:5,blur:7,spread:2,hidden:false,color:{color:'#ff0000',opacity:.5}}]},get:x=>x.shadows.map(s=>[s.style,s.offsetX,s.offsetY,s.blur,s.spread,s.color.color]),want:[['drop-shadow',3,5,7,2,'#ff0000']]},
 {k:'desfoque',mut:m=>{m.blur={value:9}},get:x=>x.blur&&x.blur.value,want:9},
 {k:'desfoque do fundo',mut:m=>{m.backgroundBlur={value:9}},get:x=>x.backgroundBlur&&x.backgroundBlur.value,want:9},
 {k:'padding de um lado só (esquerda)',mede:1,hint:'armadilha: lado único',mut:m=>{m.flex.leftPadding=40},get:(x,q)=>q.pads(x),want:[6,12,6,40]},
 {k:'gap entre linhas, com quebra',base:fixa(70,90,null,true),mut:m=>{m.flex.rowGap=18},get:(x,q)=>q.gaps(x),want:[18,4]},
 {k:'direção em coluna',mede:1,mut:m=>{m.flex.dir='column'},get:x=>x.flex.dir,want:'column'},
 {k:'alinhamento dos itens',base:fixa(200,90),mut:m=>{m.flex.alignItems='end'},get:x=>x.flex.alignItems,want:'end'},
 {k:'distribuição (justify)',base:fixa(300,60),mut:m=>{m.flex.justifyContent='space-between'},get:x=>x.flex.justifyContent,want:'space-between'},
 {k:'quebra de linha',base:fixa(70,90),mut:m=>{m.flex.wrap='wrap'},get:x=>x.flex.wrap,want:'wrap'},
 {k:'alinhamento das linhas (alignContent)',base:fixa(70,120,null,true),mut:m=>{m.flex.alignContent='space-between'},get:x=>x.flex.alignContent,want:'space-between'},
 {k:'raiz de hug para fixo',mede:1,mut:m=>m.resize(260,70),get:x=>[...rd(x),x.flex.horizontalSizing],want:[260,70,'fix']},
 {k:'raiz de fixo para hug',mede:1,base:fixa(300,60),mut:m=>{m.flex.horizontalSizing='auto'},get:x=>x.flex.horizontalSizing,want:'auto'},
 {k:'filho passa a preencher (fill)',mede:1,base:fixa(300,60),alvo:'Ico',mut:x=>{x.layoutChild.horizontalSizing='fill'},get:x=>x.layoutChild.horizontalSizing,want:'fill'},
 {k:'largura mínima do filho',base:fixa(100,60,{h:'fill'}),alvo:'Ico',mut:x=>{x.layoutChild.minWidth=60},get:x=>[x.layoutChild.minWidth,Math.round(x.width)],want:[60,60]},
 {k:'largura máxima do filho',base:fixa(300,60,{h:'fill'}),alvo:'Ico',mut:x=>{x.layoutChild.maxWidth=50},get:x=>[x.layoutChild.maxWidth,Math.round(x.width)],want:[50,50]},
 {k:'altura máxima do filho',base:fixa(300,100,{v:'fill'}),alvo:'Ico',mut:x=>{x.layoutChild.maxHeight=30},get:x=>[x.layoutChild.maxHeight,Math.round(x.height)],want:[30,30]},
 {k:'margem do filho',mede:1,alvo:'Ico',mut:x=>{x.layoutChild.leftMargin=15},get:x=>[x.layoutChild.topMargin,x.layoutChild.rightMargin,x.layoutChild.bottomMargin,x.layoutChild.leftMargin],want:[0,0,0,15]},
 {k:'alinhamento próprio do filho',base:fixa(200,90),alvo:'Ico',mut:x=>{x.layoutChild.alignSelf='end'},get:x=>x.layoutChild.alignSelf,want:'end'},
 {k:'filho em posição absoluta',mede:1,alvo:'Ico',mut:x=>{x.layoutChild.absolute=true},get:x=>x.layoutChild.absolute,want:true},
 {k:'z-index do filho',alvo:'Ico',mut:x=>{x.layoutChild.zIndex=3},get:x=>x.layoutChild.zIndex,want:3},
 {k:'tamanho da fonte',mede:1,alvo:'Label',mut:x=>{x.fontSize='24'},get:x=>String(x.fontSize),want:'24'},
 {k:'família da fonte',mede:1,alvo:'Label',mut:x=>{const F=penpot.fonts.all,f=F.find(f=>f.fontFamily==='Roboto')||F.find(f=>f.fontId!==x.fontId); if(!f) throw new Error('sem segunda fonte'); x.fontFamily=f.fontFamily},get:x=>x.fontFamily},
 {k:'peso da fonte',mede:1,alvo:'Label',mut:x=>{x.fontWeight='700'},get:x=>String(x.fontWeight),want:'700'},
 {k:'itálico',alvo:'Label',mut:x=>{x.fontStyle='italic'},get:x=>x.fontStyle,want:'italic'},
 {k:'altura da linha',mede:1,alvo:'Label',mut:x=>{x.lineHeight='2'},get:x=>String(x.lineHeight),want:'2'},
 {k:'espaço entre letras',mede:1,alvo:'Label',mut:x=>{x.letterSpacing='3'},get:x=>String(x.letterSpacing),want:'3'},
 {k:'alinhamento do texto',alvo:'Label',mut:x=>{x.align='center'},get:x=>x.align,want:'center'},
 {k:'maiúsculas',mede:1,alvo:'Label',mut:x=>{x.textTransform='uppercase'},get:x=>x.textTransform,want:'uppercase'},
 {k:'sublinhado',alvo:'Label',mut:x=>{x.textDecoration='underline'},get:x=>x.textDecoration,want:'underline'},
 {k:'cor do texto',alvo:'Label',mut:x=>{x.fills=cor('#ff0000')},get:(x,q)=>q.fill(x),want:'#ff0000'},
 {k:'texto de largura automática para fixa',mede:1,alvo:'Label',mut:x=>{x.growType='fixed'; x.resize(120,30)},get:x=>[x.growType,...rd(x)],want:['fixed',120,30]},
 {k:'esconder filho',mede:1,alvo:'Ico',mut:x=>{x.hidden=true},get:x=>x.hidden,want:true},
 {k:'travar filho',alvo:'Ico',mut:x=>{x.blocked=true},get:x=>x.blocked,want:true},
 {k:'renomear filho',mut:(m,q)=>{q.find(m,'Ico').name='Simbolo'},get:x=>nomes(x).sort(),want:['Label','Simbolo']},
 {k:'girar filho',alvo:'Ico',mut:x=>{x.rotation=30},get:x=>x.rotation,want:30},
 {k:'espelhar filho',alvo:'Ico',hint:'auditoria: flip fora de sync-attrs',mut:x=>{x.flipX=true},get:x=>x.flipX,want:true},
 {k:'restrições do filho',base:solta,livre:1,alvo:'Ico',mut:x=>{x.constraintsHorizontal='right'; x.constraintsVertical='bottom'},get:x=>[x.constraintsHorizontal,x.constraintsVertical],want:['right','bottom']},
 {k:'posição do filho, sem layout',base:solta,alvo:'Ico',mut:x=>{x.parentX=150},get:x=>Math.round(x.parentX),want:150},
 {k:'redimensionar raiz sem layout, filho preso à direita',mede:1,base:q=>{const b=solta(q); q.find(b,'Ico').constraintsHorizontal='right'; return b},mut:m=>m.resize(320,100),get:rd,want:[320,100]},
 {k:'recortar conteúdo',mut:m=>{m.clipContent=true},get:x=>x.clipContent,want:true},
 {k:'ordem dos filhos',mut:(m,q)=>{const l=q.find(m,'Label'); l.setParentIndex(l.parentIndex===0?1:0)},get:nomes,valida:1},
 {k:'incluir filho no principal',mede:1,mut:(m,q)=>{q.rect({name:'Novo',w:12,h:12,parent:m})},get:x=>nomes(x).sort(),want:['Ico','Label','Novo'],valida:1},
 {k:'apagar filho do principal',mede:1,mut:(m,q)=>{q.find(m,'Ico').remove()},get:nomes,want:['Label'],valida:1},
 {k:'agrupar filhos no principal',hint:'upstream 13698',base:solta,mut:(m,q)=>{penpot.group([q.find(m,'Ico'),q.find(m,'Label')]).name='Grupo'},get:nomes,want:['Grupo'],valida:1},
 {k:'interação no principal',hint:'auditoria: interactions fora de sync-attrs',alvo:'Ico',mut:x=>{x.addInteraction('click',{type:'open-url',url:'https://example.com'})},get:x=>x.interactions.length,want:1},
 {k:'esconder no modo de visualização',hint:'auditoria: hide-in-viewer fora de sync-attrs',mut:m=>{m.showInViewMode=false},get:x=>x.showInViewMode,want:false},
 {k:'grid: trilha de coluna',base:grade,mut:m=>{m.grid.setColumn(0,'fixed',40)},get:x=>x.grid.columns.map(t=>[t.type,t.value]).slice(0,1),want:[['fixed',40]]},
 {k:'grid: filho preenche a célula',hint:'auditoria 8',base:grade,alvo:'Ico',mut:x=>{x.layoutChild.horizontalSizing='fill'},get:x=>x.layoutChild.horizontalSizing,want:'fill'},
 {k:'grid: margem do filho',hint:'auditoria 8',base:grade,alvo:'Ico',mut:x=>{x.layoutChild.leftMargin=12},get:x=>x.layoutChild.leftMargin,want:12},
 {k:'grid: alinhamento próprio do filho',hint:'auditoria 8',base:grade,alvo:'Ico',mut:x=>{x.layoutChild.alignSelf='end'},get:x=>x.layoutChild.alignSelf,want:'end'}];
const PAR=[[1,false],[2,true],[4,false],[1,true],[2,false],[4,true]];
const girada=(rot,kind)=>caso(`espelhar o principal com cópia ${rot?'girada':'reta'}`,'upstream 13931',kind,
 async q=>cena(q,{base:solta,antes:(q,x)=>{if(rot) q.s(x.copy).rotation=30},mut:(q,x)=>{q.s(x.main).flipX=true}}),
 async(q,c)=>{q.eq('principal espelhado',q.s(c.main).flipX,true); q.eq('cópia espelhada',q.s(c.copy).flipX,true); q.eq('giro da cópia',(r=>Math.min(r,360-r))(Math.abs(q.s(c.copy).rotation)%360),rot?30:0,1); q.eq('largura',q.s(c.copy).width,200,1)});
const tela=outra=>caso(`cópia dentro de uma tela que abraça: texto cresce, a tela cresce (${outra?'outra':'mesma'} página)`,'upstream 13536 / 13039',outra?'probe':'control',
 async q=>{const x=await cena(q,{outra}); await q.open(x.page); const t=q.board({name:'Tela',flex:{pad:10,dir:'column'}}); t.appendChild(q.s(x.copy)); await q.settle(); await q.open(x.mp); q.find(x.main,'Label').characters='Texto bem mais comprido'; outra?await q.syncOff():await q.sync(); return {...x,tela:t.id,antesDeAbrir:q.size(t.id)}},
 async(q,c)=>{igual(q,q.s(c.main),q.s(c.copy)); q.note('tela antes de abrir a página',c.antesDeAbrir); q.eq('largura da tela',q.s(c.tela).width,q.s(c.main).width+20,1); q.eq('altura da tela',q.s(c.tela).height,q.s(c.main).height+20,1)});
const especiais=()=>[
 caso('largura mínima na raiz do componente chega na cópia','auditoria 9','probe',async q=>{const p=await q.newPage(); const v=q.board({name:'Vitrine',w:300,h:100}); q.flex(v,{h:'fix',v:'fix'}); const b=peca(q); v.appendChild(b); const c=q.comp('Base',b); const t=q.board({name:'Tela',flex:{}}); const i=q.inst(c,t); await q.settle(); c.mainInstance().layoutChild.minWidth=140; await q.sync(); return {page:p.id,main:c.mainInstance().id,copy:i.id}},
  async(q,c)=>{q.eq('principal',q.s(c.main).layoutChild.minWidth,140); q.eq('cópia',q.s(c.copy).layoutChild.minWidth,140)}),
 caso('margem na raiz do componente não vaza para a cópia','auditoria 9 (margem é da posição, não da peça)','control',async q=>{const p=await q.newPage(); const v=q.board({name:'Vitrine',w:300,h:100}); q.flex(v,{h:'fix',v:'fix'}); const b=peca(q); v.appendChild(b); const c=q.comp('Base',b); const t=q.board({name:'Tela',flex:{}}); const i=q.inst(c,t); await q.settle(); c.mainInstance().layoutChild.leftMargin=20; await q.sync(); return {page:p.id,main:c.mainInstance().id,copy:i.id}},
  async(q,c)=>{q.eq('principal',q.s(c.main).layoutChild.leftMargin,20); q.eq('cópia',q.s(c.copy).layoutChild.leftMargin,0)}),
 caso('peça hug com um único filho em fill não desaparece','upstream 13403','probe',async q=>cena(q,{base:q=>{const b=q.board({name:'Base',flex:{pad:0}}); q.rect({name:'Ico',w:60,h:30,parent:b}); return b},mut:(q,x)=>{q.item(q.find(x.main,'Ico'),{h:'fill',v:'fill'})}}),
  async(q,c)=>{q.ok('principal continua visível',q.s(c.main).width>=20&&q.s(c.main).height>=10,q.size(c.main)); q.ok('cópia continua visível',q.s(c.copy).width>=20&&q.s(c.copy).height>=10,q.size(c.copy))}),
 caso('principal de flex para grid','upstream 11417','probe',async q=>cena(q,{base:fixa(200,60),mut:async(q,x)=>{const m=q.s(x.main); m.flex.remove(); await q.wt(400); m.addGridLayout()}}),
  async(q,c)=>{q.ok('principal é grid',!!q.s(c.main).grid); q.ok('cópia é grid',!!q.s(c.copy).grid); q.eq('ordem dos filhos',q.kids(c.copy),q.kids(c.main)); igual(q,q.s(c.main),q.s(c.copy)); valido(q,c)}),
 caso('flex em fill dentro de grid acompanha a raiz','upstream 7598 / 8013','probe',async q=>cena(q,{base:q=>{const b=q.board({name:'Base',w:200,h:80}); const g=b.addGridLayout(); while(g.rows.length<1) g.addRow('flex',1); while(g.columns.length<1) g.addColumn('flex',1); const f=q.board({name:'Barra',flex:{}}); q.rect({name:'Ico',parent:f}); g.appendChild(f,1,1); b.resize(200,80); q.item(f,{h:'fill'}); return b},mut:(q,x)=>q.s(x.main).resize(320,80)}),
  async(q,c)=>{const w=q.s(c.main).width; q.eq('raiz do principal',w,320,1); q.eq('barra no principal',q.find(c.main,'Barra').width,w,1); q.eq('barra na cópia',q.find(c.copy,'Barra').width,w,1)}),
 girada(false,'control'),girada(true,'probe'),
 caso('mudança no principal do meio (N2) chega na cópia de N3, em outra página','cascata a partir do meio','probe',async q=>cena(q,{n:3,outra:true,mut:(q,x)=>{q.s(x.mid[0]).fills=cor('#00ff00'); poePad(q.s(x.mid[0]),[9,9,9,9])}}),
  async(q,c)=>{const b=q.find(c.copy,'N2'); q.eq('cor',q.fill(b),'#00ff00'); q.eq('padding',q.pads(b),[9,9,9,9]); igual(q,q.s(c.mid[0]),b); semOv(q,c.copy)}),
 caso('peça aninhada vira fill no principal do meio: cópia de N3 acompanha','cascata a partir do meio','probe',async q=>cena(q,{n:3,antes:async(q,x)=>{q.s(x.mid[0]).resize(300,60); await q.sync()},mut:(q,x)=>{q.find(x.mid[0],'Base').layoutChild.horizontalSizing='fill'}}),
  async(q,c)=>{const b=q.find(c.copy,'Base'); q.eq('N2 na cópia',q.find(c.copy,'N2').width,300,1); q.eq('sizing',b.layoutChild.horizontalSizing,'fill'); q.eq('largura',b.width,292,1); q.eq('largura no principal',q.find(c.mid[0],'Base').width,292,1)}),
 caso('três edições seguidas no principal, sem pausa','-','control',async q=>cena(q,{n:2,mut:(q,x)=>{for(const k of [10,20,30]) q.s(x.main).flex.leftPadding=k}}),
  async(q,c)=>{const b=q.find(c.copy,'Base'); q.eq('padding',q.pads(b),[6,12,6,30]); igual(q,q.s(c.main),b); abraca(q,c.copy,2)}),
 caso('trocar de página logo após editar o principal','armadilha: sincronização cancelada ao trocar de página','probe',async q=>{const x=await cena(q,{outra:true}); poePad(q.s(x.main),[6,12,6,30]); await q.open(x.page); await q.syncOff(); return x},
  async(q,c)=>{q.eq('principal',q.pads(c.main),[6,12,6,30]); q.eq('cópia',q.pads(c.copy),[6,12,6,30]); igual(q,q.s(c.main),q.s(c.copy))}),
 tela(false),tela(true)];
return [...critico.flatMap(P=>PAR.map(([n,o])=>prop(P,n,o,n===1&&!o?'control':'probe'))),...outras.map((P,i)=>{const [n,o]=PAR[i%6]; return prop(P,n,o,n===1&&!o?'control':'probe')}),...especiais()];
})()
