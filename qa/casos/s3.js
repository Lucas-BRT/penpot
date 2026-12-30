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
// ---- ajudantes de tokens. Valores compostos (tipografia, sombra) são objetos, que q.tok/q.setTok não aceitam
const cria=async(q,tipo,n,v,set)=>{if(typeof v!=='object') return q.tok(tipo,n,v,set); const s=set||q.set(); s.addToken({type:tipo,name:q.T(n),value:v}); await q.wt(120); return q.t(n,s)};
const religa=async(q,s)=>{s.toggleActive(); await q.wt(700); if(!s.active) s.toggleActive(); await q.settle(1500)}; // propaga
const troca=async(q,V,set)=>{const s=set||q.set(); for(const [n,v] of Object.entries(V)) q.t(n,s).value=typeof v==='object'?v:String(v); await q.wt(300); await religa(q,s)}; // muda um ou mais tokens e propaga uma vez
const tks=(q,x,ps)=>ps.map(p=>q.tk(x,p)??null);
const hug=x=>{const f=x.flex,k=x.children.filter(c=>!c.hidden&&!(c.layoutChild&&c.layoutChild.absolute)),m=c=>c.layoutChild?c.layoutChild.leftMargin+c.layoutChild.rightMargin:0; return f.leftPadding+f.rightPadding+k.reduce((a,c)=>a+c.bounds.width+m(c),0)+f.columnGap*(k.length-1)}; // largura que um flex em linha, hug, deve ter
const TIP=(o={})=>({fontSizes:'14',fontWeight:'400',lineHeight:'1.2',letterSpacing:'0',textCase:'none',textDecoration:'none',...o});
let N=0; const caso=(title,hint,kind,step,check)=>({id:'S3-'+String(++N).padStart(3,'0'),title,hint,kind,steps:Array.isArray(step)?step:[step],check});
// o principal, a cópia ajustada (copy) e uma cópia intacta (livre) da mesma peça
const par=async(q,{n,outra,base,ov,mut})=>cena(q,{n,outra,base,antes:async(q,x)=>{const v=q.inst(q.s(x.main).component()); await q.settle(300); let c=x.copy; if(outra) await q.open(x.page); await ov(q,q.find(c,'Base'),x); await q.sync(); if(outra) await q.open(x.mp); return {livre:v.id}},mut});
// O: ov(alvo) ajuste na cópia; mut(alvo) muda a MESMA e OUTRA propriedade no principal; get=[mesma,outra]; fica=valor do ajuste; vem=valor novo da outra
const sobre=(O,n=1,outra=false)=>caso(`ajuste de ${O.k}${n>1||outra?': '+lugar(n,outra):''}`,O.hint||'-',O.kind||'probe',
 async q=>par(q,{n,outra,base:O.base,ov:(q,b)=>O.ov(q.find(b,O.alvo||'Base'),q),mut:(q,x)=>O.mut(q.find(x.main,O.alvo||'Base'),q)}),
 async(q,c)=>{const g=id=>{const x=q.find(q.find(id,'Base'),O.alvo||'Base'); return O.get.map(f=>f(x,q))},[m1,m2]=g(c.main),[c1,c2]=g(c.copy),[l1,l2]=g(c.livre); q.ok('principal mudou a mesma propriedade',JSON.stringify(m1)!==JSON.stringify(O.fica),m1); q.eq('principal: outra propriedade',m2,O.vem,.05);
  q.eq('cópia guarda o ajuste',c1,O.fica,.05); q.eq('cópia herda a outra propriedade',c2,O.vem,.05); q.eq('cópia sem ajuste segue tudo',[l1,l2],[m1,m2]); q.note('marcas',q.touched(q.find(q.find(c.copy,'Base'),O.alvo||'Base').id)); const b=q.find(c.copy,'Base'); if(b.flex&&b.flex.dir==='row'&&b.flex.horizontalSizing==='auto') q.eq('largura da cópia abraça os filhos',b.width,hug(b),1); abraca(q,c.copy,c.n)});
const fil=(x,q)=>q.fill(x),st=i=>(x,q)=>q.stroke(x)[i],sTr=(c,w)=>traco({strokeColor:c,strokeWidth:w}),VD='#00ff00',VM='#ff0000',AZ='#0000ff',poe=o=>x=>{Object.assign(x,o)},lc=o=>x=>{Object.assign(x.layoutChild,o)},fx=o=>x=>{Object.assign(x.flex,o)},le=k=>x=>x[k],leS=k=>x=>String(x[k]),lcg=k=>x=>x.layoutChild[k],fxg=k=>x=>x.flex[k];
const trecho=(a,b)=>x=>{const f=x.getRange(a,b).fills; return Array.isArray(f)&&f[0]?f[0].fillColor:f};
const ajustes=[
 {k:'preenchimento; o raio muda no principal',kind:'control',ov:poe({fills:cor(VM)}),mut:poe({fills:cor(VD),borderRadius:15}),get:[fil,cantos],fica:VM,vem:[15,15,15,15]},
 {k:'cor do contorno; a espessura muda no principal',hint:'grupo stroke',ov:poe({strokes:sTr(VM,1)}),mut:poe({strokes:sTr(VD,4)}),get:[st(0),st(1)],fica:VM,vem:4},
 {k:'raio de um canto; outro canto muda no principal',hint:'grupo radius',ov:poe({borderRadiusTopLeft:20}),mut:poe({borderRadiusTopLeft:1,borderRadiusBottomRight:15}),get:[le('borderRadiusTopLeft'),le('borderRadiusBottomRight')],fica:20,vem:15},
 {k:'opacidade; a mesclagem muda no principal',hint:'grupo layer-effects',ov:poe({opacity:.5}),mut:poe({opacity:.9,blendMode:'multiply'}),get:[x=>Math.round(x.opacity*100),le('blendMode')],fica:50,vem:'multiply'},
 {k:'desfoque; o desfoque de fundo muda no principal',hint:'grupo blur',ov:x=>{x.blur={value:9}},mut:x=>{x.blur={value:3}; x.backgroundBlur={value:6}},get:[x=>x.blur&&x.blur.value,x=>x.backgroundBlur&&x.backgroundBlur.value],fica:9,vem:6},
 {k:'sombra; o preenchimento muda no principal',kind:'control',ov:x=>{x.shadows=[{style:'drop-shadow',offsetX:9,offsetY:9,blur:9,spread:0,hidden:false,color:{color:VM,opacity:1}}]},mut:x=>{x.shadows=[{style:'drop-shadow',offsetX:2,offsetY:2,blur:2,spread:0,hidden:false,color:{color:AZ,opacity:1}}]; x.fills=cor(VD)},get:[x=>x.shadows.map(s=>s.offsetX),fil],fica:[9],vem:VD},
 {k:'padding esquerdo; o de cima muda no principal',hint:'grupo layout-padding',ov:fx({leftPadding:40}),mut:fx({leftPadding:20,topPadding:18}),get:[fxg('leftPadding'),fxg('topPadding')],fica:40,vem:18},
 {k:'padding; o gap muda no principal',kind:'control',ov:x=>poePad(x,[1,2,3,4]),mut:x=>{poePad(x,[9,9,9,9]); x.flex.columnGap=22},get:[(x,q)=>q.pads(x),fxg('columnGap')],fica:[1,2,3,4],vem:22},
 {k:'gap de colunas; o de linhas muda no principal',hint:'grupo layout-gap',ov:fx({columnGap:30}),mut:fx({columnGap:10,rowGap:18}),get:[fxg('columnGap'),fxg('rowGap')],fica:30,vem:18},
 {k:'margem esquerda; a de cima muda no principal',hint:'grupo layout-item-margin',alvo:'Ico',ov:lc({leftMargin:12}),mut:lc({leftMargin:5,topMargin:7}),get:[lcg('leftMargin'),lcg('topMargin')],fica:12,vem:7},
 {k:'direção; o alinhamento muda no principal',kind:'control',ov:fx({dir:'column'}),mut:fx({dir:'row-reverse',alignItems:'end'}),get:[fxg('dir'),fxg('alignItems')],fica:'column',vem:'end'},
 {k:'tamanho do filho; a rotação muda no principal',hint:'grupo geometry',alvo:'Ico',ov:x=>x.resize(40,40),mut:x=>{x.resize(25,25); x.rotation=30},get:[rd,x=>Math.round(x.rotation)],fica:[40,40],vem:30},
 {k:'posição do filho sem layout; o tamanho muda no principal',hint:'grupo geometry',base:solta,alvo:'Ico',ov:poe({parentX:120}),mut:x=>{x.parentX=30; x.resize(36,36)},get:[x=>Math.round(x.parentX),rd],fica:120,vem:[36,36]},
 {k:'preenchimento horizontal do filho; o vertical muda no principal',base:fixa(300,90),alvo:'Ico',ov:lc({horizontalSizing:'fill'}),mut:x=>{x.resize(30,30); x.layoutChild.verticalSizing='fill'},get:[lcg('horizontalSizing'),lcg('verticalSizing')],fica:'fill',vem:'fill'},
 {k:'restrição horizontal; a vertical muda no principal',hint:'grupo constraints',base:solta,alvo:'Ico',ov:poe({constraintsHorizontal:'right'}),mut:poe({constraintsHorizontal:'center',constraintsVertical:'bottom'}),get:[le('constraintsHorizontal'),le('constraintsVertical')],fica:'right',vem:'bottom'},
 {k:'conteúdo do texto; o tamanho da fonte muda no principal',hint:'upstream 13036 / 13910',alvo:'Label',ov:poe({characters:'Salvar alterações'}),mut:poe({characters:'Enviar',fontSize:'22'}),get:[le('characters'),leS('fontSize')],fica:'Salvar alterações',vem:'22'},
 {k:'conteúdo do texto; a cor muda no principal',kind:'control',alvo:'Label',ov:poe({characters:'Salvar'}),mut:poe({characters:'Enviar',fills:cor(VD)}),get:[le('characters'),fil],fica:'Salvar',vem:VD},
 {k:'cor do texto; o conteúdo muda no principal',hint:'upstream 13910',alvo:'Label',ov:poe({fills:cor(VM)}),mut:poe({fills:cor(VD),characters:'Enviar'}),get:[fil,le('characters')],fica:VM,vem:'Enviar'},
 {k:'cor do texto; o tamanho da fonte muda no principal',hint:'upstream 13910',alvo:'Label',ov:poe({fills:cor(VM)}),mut:poe({fills:cor(VD),fontSize:'22'}),get:[fil,leS('fontSize')],fica:VM,vem:'22'},
 {k:'tamanho da fonte; o conteúdo muda no principal',hint:'upstream 13910',alvo:'Label',ov:poe({fontSize:'22'}),mut:poe({fontSize:'18',characters:'Enviar'}),get:[leS('fontSize'),le('characters')],fica:'22',vem:'Enviar'},
 {k:'tamanho da fonte; o peso muda no principal',hint:'grupo text-font',alvo:'Label',ov:poe({fontSize:'22'}),mut:poe({fontSize:'18',fontWeight:'700'}),get:[leS('fontSize'),leS('fontWeight')],fica:'22',vem:'700'},
 {k:'altura da linha; o alinhamento muda no principal',hint:'grupo text-display',alvo:'Label',ov:poe({lineHeight:'2'}),mut:poe({lineHeight:'1.4',align:'center'}),get:[leS('lineHeight'),le('align')],fica:'2',vem:'center'},
 {k:'maiúsculas; o tamanho da fonte muda no principal',hint:'text-transform sem grupo próprio',alvo:'Label',ov:poe({textTransform:'uppercase'}),mut:poe({textTransform:'capitalize',fontSize:'22'}),get:[le('textTransform'),leS('fontSize')],fica:'uppercase',vem:'22'},
 {k:'cor de uma palavra; o tamanho da fonte muda no principal',hint:'upstream 13912',base:q=>peca(q,{label:'Salvar tudo'}),alvo:'Label',ov:x=>{x.getRange(0,6).fills=cor(VM)},mut:poe({fills:cor(VD),fontSize:'22'}),get:[trecho(0,6),leS('fontSize')],fica:VM,vem:'22'},
 {k:'cor de uma palavra; o conteúdo muda no principal',hint:'upstream 13912',base:q=>peca(q,{label:'Salvar tudo'}),alvo:'Label',ov:x=>{x.getRange(0,6).fills=cor(VM)},mut:poe({fills:cor(VD),characters:'Enviar tudo'}),get:[trecho(0,6),le('characters')],fica:VM,vem:'Enviar tudo'},
 {k:'filho escondido na cópia; a cor dele muda no principal',hint:'visibilidade',alvo:'Ico',ov:poe({hidden:true}),mut:x=>{x.fills=cor(VD); x.hidden=true; x.hidden=false},get:[le('hidden'),fil],fica:true,vem:VD},
 {k:'filho mostrado na cópia (escondido no principal); a cor dele muda',hint:'visibilidade',base:q=>{const b=peca(q); q.find(b,'Ico').hidden=true; return b},alvo:'Ico',ov:poe({hidden:false}),mut:poe({fills:cor(VD)}),get:[le('hidden'),fil],fica:false,vem:VD},
 {k:'nome do filho; a cor dele muda no principal',kind:'control',ov:(x,q)=>{q.find(x,'Ico').name='Simbolo'},mut:(x,q)=>{const i=q.find(x,'Ico'); i.name='Figura'; i.fills=cor(VD)},get:[x=>x.children.map(c=>c.name).filter(n=>n!=='Label')[0],(x,q)=>q.fill(x.children.find(c=>c.type==='rectangle'))],fica:'Simbolo',vem:VD}];
const FUNDO=[0,6,15,17]; // repetidos com a peça no nível 3, cópia em outra página
// ---- tokens como ajuste da cópia: muda-se algo sem relação no principal; o token e o valor devem ficar
const PD=['paddingTop','paddingRight','paddingBottom','paddingLeft'];
const tokAj=(k,tipo,ps,v,get,want,{alvo='Base',hint='auditoria 1',kind='probe',n=1}={})=>caso(`token de ${k} aplicado só na cópia sobrevive a mudança no principal`+(n>1?` (nível ${n})`:''),hint,kind,
 async q=>par(q,{n,ov:async(q,b)=>{await cria(q,tipo,'a',v); await q.apply(q.find(b,alvo),'a',ps)},mut:(q,x)=>{q.s(x.main).fills=cor(VD)}}),
 async(q,c)=>{const b=q.find(c.copy,'Base'),x=q.find(b,alvo); if(tipo!=='color') q.eq('cor herdada do principal',q.fill(b),VD); q.eq('valor',get(x,q),want,.05); q.eq('token',tks(q,x,ps),ps.map(()=>q.T('a'))); q.ok('marcado como ajuste',(q.touched(x.id)||[]).length>0,q.touched(x.id))});
// ---- valor bruto na cópia, token no principal depois
const bruto=(k,tipo,ps,alvo,ov,v1,v2,get,fica)=>caso(`${k} ajustado na cópia; principal ganha token e o token muda`,'auditoria 4','probe',
 async q=>par(q,{ov:(q,b)=>ov(q.find(b,alvo)),mut:async(q,x)=>{await cria(q,tipo,'a',v1); await q.apply(q.find(x.main,alvo),'a',ps); await q.sync(); await troca(q,{a:v2})}}),
 async(q,c)=>{const x=q.find(q.find(c.copy,'Base'),alvo); q.eq('ajuste continua',get(x,q),fica); q.eq('cópia sem o token',tks(q,x,ps),ps.map(()=>null)); q.eq('cópia sem ajuste tem o token',tks(q,q.find(c.livre,alvo),ps),ps.map(()=>q.T('a')))});
// ---- biblioteca: cor ou tipografia usada no principal
const bib=(title,hint,antes,mut,check,kind='probe')=>caso(title,hint,kind,async q=>{const p=await q.newPage(),c=q.comp('Base',peca(q)); const a=antes(q,q.s(c.mainInstance().id)); await q.settle(); const top=ninho(q,c,2),i=q.inst(c),j=q.inst(top); await q.settle(); await mut(q,a,q.s(c.mainInstance().id)); await q.sync(); return {page:p.id,main:c.mainInstance().id,c1:i.id,c2:j.id}},
 async(q,c)=>{check(q,q.s(c.main),'principal'); check(q,q.s(c.c1),'cópia'); check(q,q.find(c.c2,'Base'),'cópia nível 2'); semOv(q,c.c1); semOv(q,c.c2,'nível 2: ')});
const libCor=(q,x)=>{const k=q.L.createColor(); k.name='Marca '+q.ID; k.color='#112233'; x.fills=[k.asFill()]; return k};
const libTip=(q,m)=>{const k=q.L.createTypography(); k.name='Titulo '+q.ID; k.fontSize='16'; k.applyToText(q.find(m,'Label')); return k};
// ---- níveis: N2 contém a Base; cópia de N2 (ou N3). meio = Base dentro do principal de N2; fora = Base dentro da cópia
const nivel=(title,kind,passos,check,o={})=>caso(title,o.hint||'ajuste em nível intermediário',kind,async q=>cena(q,{n:o.n||2,outra:o.outra,antes:async(q,x)=>{for(const f of passos.slice(0,-1)){await f(q,q.find(x.mid[0],'Base'),q.find(x.copy,'Base'),q.s(x.main),x); await q.sync()}},mut:(q,x)=>passos[passos.length-1](q,q.find(x.mid[0],'Base'),q.find(x.copy,'Base'),q.s(x.main),x)}),
 async(q,c)=>check(q,q.find(c.mid[0],'Base'),q.find(c.copy,'Base'),q.s(c.main),c));
// ---- restaurar e enviar ao principal
const volta=(title,hint,kind,o,ov,check)=>caso(title,hint,kind,async q=>{const x=await cena(q,o); await ov(q,x); await q.settle(); const r=await (o.quem?o.quem(q,x):q.s(x.copy)); r.resetOverrides(); await q.settle(1200); q.s(x.main).borderRadius=15; await q.sync(); return x},check); // depois de restaurar, o principal muda o raio
const envia=(title,hint,o,ov,check,kind='probe')=>caso(title,hint,kind,async q=>par(q,{...o,ov:async(q,b,x)=>{await ov(q,b,x); await q.settle(); q.s(x.copy).updateMain(); await q.settle(1500)}}),check);
const troca2=async(q,x)=>{const b=q.board({name:'Outro',w:30,h:30,fill:VM}); const c=q.comp('Outro',b); await q.settle(300); q.s(x.copy).children[0].swapComponent(c); await q.settle(1200)};
const DESENHA=`
v=g.locator('.viewport-controls').first.bounding_box(); g.keyboard.press('Escape'); g.keyboard.press('b'); g.wait_for_timeout(400)
x,y,w,h=v['x'],v['y'],v['width'],v['height']
g.mouse.move(x+w*.3,y+h*.2); g.mouse.down(); g.mouse.move(x+w*.5,y+h*.5,steps=6); g.mouse.move(x+w*.75,y+h*.85,steps=6); g.mouse.up(); g.wait_for_timeout(1500); g.keyboard.press('Escape')`;
const estrutura=(title,faz)=>caso(title,'upstream 10611','probe',async q=>{const x=await cena(q,{}); let erro=''; try{faz(q,q.s(x.copy))}catch(e){erro=String(e).slice(0,160)} await q.settle(); q.s(x.main).borderRadius=15; await q.sync(); return {...x,erro}},
 async(q,c)=>{q.note('erro',c.erro); const m=q.kids(c.main),k=q.kids(c.copy); q.eq('mesmos filhos, na mesma ordem, que o principal',k,m); q.eq('cópia ainda segue o principal',cantos(q.s(c.copy)),[15,15,15,15]); valido(q,c)});
const resto=()=>[
 tokAj('padding','spacing',PD,24,(x,q)=>q.pads(x),[24,24,24,24]),
 tokAj('padding','spacing',PD,24,(x,q)=>q.pads(x),[24,24,24,24],{n:2}),
 tokAj('margem','spacing',['marginLeft'],14,lcg('leftMargin'),14,{alvo:'Ico'}),
 tokAj('gap','spacing',['columnGap'],24,fxg('columnGap'),24,{hint:'auditoria 1 / #known1'}),
 tokAj('tipografia','typography',['typography'],TIP({fontSizes:'22'}),leS('fontSize'),'22',{alvo:'Label'}),
 tokAj('caixa do texto','textCase',['textCase'],'uppercase',le('textTransform'),'uppercase',{alvo:'Label'}),
 tokAj('decoração do texto','textDecoration',['textDecoration'],'underline',le('textDecoration'),'underline',{alvo:'Label'}),
 tokAj('raio','borderRadius',['borderRadiusTopLeft','borderRadiusTopRight','borderRadiusBottomRight','borderRadiusBottomLeft'],20,cantos,[20,20,20,20],{hint:'par de controle da auditoria 1',kind:'control'}),
 tokAj('preenchimento','color',['fill'],VM,fil,VM,{hint:'par de controle da auditoria 1',kind:'control'}),
 tokAj('tamanho da fonte','fontSizes',['fontSize'],22,leS('fontSize'),'22',{alvo:'Label',hint:'par de controle da auditoria 1',kind:'control'}),
 bruto('tamanho da fonte','fontSizes',['fontSize'],'Label',poe({fontSize:'30'}),16,18,leS('fontSize'),'30'),
 bruto('cor do texto','color',['fill'],'Label',poe({fills:cor(VM)}),AZ,VD,fil,VM),
 bruto('preenchimento','color',['fill'],'Base',poe({fills:cor(VM)}),AZ,VD,fil,VM),
 bruto('padding','spacing',PD,'Base',x=>poePad(x,[30,30,30,30]),10,14,(x,q)=>q.pads(x),[30,30,30,30]),
 bib('cor da biblioteca muda; depois o principal troca de cor','auditoria 12',libCor,async(q,k,m)=>{k.color='#aabbcc'; await q.sync(); m.fills=cor(VM)},(q,b,r)=>q.eq(r,q.fill(b),VM)),
 bib('cor da biblioteca muda: cópias seguem','auditoria 12 (valor chega, mas a marca de ajuste não deve aparecer)',libCor,(q,k)=>{k.color='#aabbcc'},(q,b,r)=>q.eq(r,q.fill(b),'#aabbcc')),
 bib('cor da biblioteca no texto muda; depois o texto do principal muda','auditoria 12 / upstream 13910',(q,m)=>libCor(q,q.find(m,'Label')),async(q,k,m)=>{k.color='#aabbcc'; await q.sync(); const t=q.find(m,'Label'); t.characters='Enviar'; t.fontSize='22'},(q,b,r)=>{const t=q.find(b,'Label'); q.eq(r,[t.characters,String(t.fontSize),q.fill(t)],['Enviar','22','#aabbcc'])}),
 bib('tipografia da biblioteca muda; depois a cor e o texto do principal mudam','auditoria 12',libTip,async(q,k,m)=>{k.fontSize='24'; await q.sync(); const t=q.find(m,'Label'); t.characters='Enviar'; t.fills=cor(VM)},(q,b,r)=>{const t=q.find(b,'Label'); q.eq(r,[t.characters,String(t.fontSize),q.fill(t)],['Enviar','24',VM]); if(b.flex) q.eq(r+': largura',b.width,hug(b),1)}),
 // ---- níveis
 nivel('ajuste no meio vence a Base','control',[(q,m)=>{m.fills=cor(VM)},(q,m,f,b)=>{b.fills=cor(VD)}],(q,m,f,b,c)=>{q.eq('Base',q.fill(b),VD); q.eq('no principal do meio',q.fill(m),VM); q.eq('na cópia de fora',q.fill(f),VM); semOv(q,c.copy)}),
 nivel('ajuste no meio: outra propriedade da Base passa até a cópia de fora','probe',[(q,m)=>{m.fills=cor(VM)},(q,m,f,b)=>{poePad(b,[10,20,30,40])}],(q,m,f,b)=>{q.eq('no meio',q.pads(m),[10,20,30,40]); q.eq('na cópia de fora',q.pads(f),[10,20,30,40]); q.eq('cor do meio',q.fill(f),VM); igual(q,m,f)},{n:3,outra:true}),
 nivel('ajuste de fora vence o do meio','probe',[(q,m,f)=>{f.fills=cor(AZ)},(q,m)=>{m.fills=cor(VM)}],(q,m,f)=>{q.eq('meio',q.fill(m),VM); q.eq('fora',q.fill(f),AZ)}),
 nivel('ajuste de fora na cor; o meio muda o padding','probe',[(q,m,f)=>{f.fills=cor(AZ)},(q,m)=>{poePad(m,[10,20,30,40])}],(q,m,f)=>{q.eq('cor de fora',q.fill(f),AZ); q.eq('padding do meio',q.pads(f),[10,20,30,40]); igual(q,m,f)}),
 nivel('texto ajustado no meio aparece na cópia de fora e sobrevive à Base','probe',[(q,m)=>{q.find(m,'Label').characters='Salvar'},(q,m,f,b)=>{const t=q.find(b,'Label'); t.characters='Enviar'; t.fontSize='22'}],(q,m,f)=>{for(const [r,x] of [['meio',m],['fora',f]]){const t=q.find(x,'Label'); q.eq(r,[t.characters,String(t.fontSize)],['Salvar','22'])} igual(q,m,f)},{n:3,hint:'upstream 13036, nível 3'}),
 nivel('ajuste do meio é restaurado: a cópia de fora volta a seguir a Base','probe',[(q,m)=>{m.fills=cor(VM)},(q,m)=>m.resetOverrides(),(q,m,f,b)=>{b.fills=cor(VD)}],(q,m,f,b,c)=>{q.eq('meio',q.fill(m),VD); q.eq('fora',q.fill(f),VD); semOv(q,c.copy)}),
 // ---- resetOverrides
 volta('restaurar volta cor, texto e padding e a cópia segue o principal','restaurar','control',{},(q,x)=>{const c=q.s(x.copy); c.fills=cor(VM); q.find(c,'Label').characters='Salvar tudo agora'; poePad(c,[20,20,20,20])},
  async(q,c)=>{q.eq('cor',q.fill(c.copy),q.fill(c.main)); q.eq('texto',q.find(c.copy,'Label').characters,'Button'); q.eq('padding',q.pads(c.copy),[6,12,6,12]); q.eq('raio novo',cantos(q.s(c.copy)),[15,15,15,15]); igual(q,q.s(c.main),q.s(c.copy)); semOv(q,c.copy)}),
 volta('restaurar a cópia de fora limpa ajustes no nível 3','restaurar','probe',{n:3},(q,x)=>{const b=q.find(x.copy,'Base'); b.fills=cor(VM); q.find(b,'Label').characters='Salvar tudo agora'},
  async(q,c)=>{const b=q.find(c.copy,'Base'); q.eq('cor',q.fill(b),q.fill(c.main)); q.eq('texto',q.find(b,'Label').characters,'Button'); igual(q,q.s(c.main),b); abraca(q,c.copy,3); semOv(q,c.copy)}),
 volta('restaurar só a peça de dentro volta ao que o N2 define, não à Base','restaurar por nível','probe',{n:2,quem:(q,x)=>q.find(x.copy,'Base')},async(q,x)=>{q.find(x.mid[0],'Base').fills=cor(VM); await q.sync(); q.find(x.copy,'Base').fills=cor(AZ)},
  async(q,c)=>{q.eq('N2',q.fill(q.find(c.mid[0],'Base')),VM); q.eq('cópia',q.fill(q.find(c.copy,'Base')),VM); q.eq('raio novo',cantos(q.find(c.copy,'Base')),[15,15,15,15])}),
 volta('restaurar não tira o fill da cópia na tela','upstream 5923','probe',{},async(q,x)=>{const t=q.board({name:'Tela',w:400,h:100}); q.flex(t,{h:'fix',v:'fix'}); t.appendChild(q.s(x.copy)); q.s(x.copy).layoutChild.horizontalSizing='fill'; await q.settle(); q.s(x.copy).fills=cor(VM)},
  async(q,c)=>{q.eq('cor restaurada',q.fill(c.copy),q.fill(c.main)); q.eq('sizing',q.s(c.copy).layoutChild.horizontalSizing,'fill'); q.eq('largura',q.s(c.copy).width,400,1)}),
 volta('restaurar não move a cópia de lugar','restaurar','control',{},(q,x)=>{const c=q.s(x.copy); c.x=333; c.y=222; c.fills=cor(VM)},async(q,c)=>{q.eq('x',q.s(c.copy).x,333,1); q.eq('y',q.s(c.copy).y,222,1); q.eq('cor',q.fill(c.copy),q.fill(c.main))}),
 volta('restaurar a cópia de fora desfaz a peça trocada','restaurar com troca (Figma: reset all)','probe',{n:2},troca2,
  async(q,c)=>{q.eq('voltou a Base',q.kids(c.copy),['Base']); const b=q.s(c.copy).children[0]; q.ok('peça visível',!!b&&!b.hidden&&b.width>1,b&&q.size(b)); if(b&&b.name==='Base') igual(q,q.s(c.main),b); q.eq('tamanho do conjunto',q.s(c.copy).width,q.s(c.main).width+8,1); valido(q,c)}),
 volta('restaurar a própria peça trocada: ela não some','armadilha: resetOverrides em peça trocada','probe',{n:2,quem:(q,x)=>q.s(x.copy).children[0]},troca2,
  async(q,c)=>{const b=q.s(c.copy).children[0]; q.note('peça que ficou',b&&b.name); if(q.ok('a peça existe',!!b)){q.ok('visível',!b.hidden&&b.width>1&&b.height>1,q.size(b)); q.eq('dentro do conjunto (x)',b.parentX,4,1); q.eq('conjunto abraça',q.s(c.copy).width,b.width+8,1)} valido(q,c)}),
 // ---- enviar ao principal
 envia('enviar cor ao principal: as outras cópias seguem','enviar ao principal',{},(q,b)=>{b.fills=cor(VM)},async(q,c)=>{q.eq('principal',q.fill(c.main),VM); q.eq('outra cópia',q.fill(c.livre),VM); q.eq('a própria cópia',q.fill(c.copy),VM); semOv(q,c.copy); semOv(q,c.livre,'outra: ')},'control'),
 envia('enviar texto e padding ao principal: medidas das outras cópias seguem','enviar ao principal / upstream 13536',{},(q,b)=>{q.find(b,'Label').characters='Salvar tudo agora'; poePad(b,[10,20,30,40])},async(q,c)=>{for(const [r,id] of [['principal',c.main],['outra cópia',c.livre]]){q.eq(r,[q.find(id,'Label').characters,q.pads(id)],['Salvar tudo agora',[10,20,30,40]]); igual(q,q.s(c.copy),q.s(id),r+': ')} semOv(q,c.copy)}),
 envia('enviar token de cor ao principal','enviar ao principal',{},async(q,b)=>{await cria(q,'color','a',VM); await q.apply(b,'a',['fill'])},async(q,c)=>{for(const [r,id] of [['principal',c.main],['outra cópia',c.livre],['a própria cópia',c.copy]]) q.eq(r,[q.fill(id),q.tk(id,'fill')],[VM,q.T('a')])}),
 envia('enviar token de gap ao principal','enviar ao principal / auditoria #known1',{},async(q,b)=>{await cria(q,'spacing','a',24); await q.apply(b,'a',['columnGap'])},async(q,c)=>{for(const [r,id] of [['principal',c.main],['outra cópia',c.livre],['a própria cópia',c.copy]]) q.eq(r,[q.gaps(id)[1],q.tk(id,'columnGap')??null],[24,q.T('a')])}),
 envia('enviar filho escondido ao principal','enviar ao principal',{},(q,b)=>{q.find(b,'Ico').hidden=true},async(q,c)=>{for(const [r,id] of [['principal',c.main],['outra cópia',c.livre]]) q.eq(r,q.find(id,'Ico').hidden,true); igual(q,q.s(c.main),q.s(c.livre))}),
 envia('enviar a partir da cópia de N2: muda o N2, não a Base','enviar ao principal, nível 2',{n:2},(q,b)=>{b.fills=cor(VM); poePad(b,[10,20,30,40])},async(q,c)=>{const m=q.find(c.mid[0],'Base'); q.eq('dentro do N2',[q.fill(m),q.pads(m)],[VM,[10,20,30,40]]); q.eq('Base intacta',[q.fill(c.main),q.pads(c.main)],['#3366ff',[6,12,6,12]]); q.eq('cópia da Base intacta',q.fill(c.livre),'#3366ff'); q.eq('a própria cópia',q.fill(q.find(c.copy,'Base')),VM); igual(q,m,q.find(c.copy,'Base')); semOv(q,c.copy); valido(q,c)}),
 envia('enviar ao principal respeita o ajuste de outra cópia','enviar ao principal',{},async(q,b,x)=>{const o=q.inst(q.s(x.main).component()); o.name='Ajustada'; o.fills=cor(AZ); await q.settle(); b.fills=cor(VM); b.borderRadius=15},async(q,c)=>{const o=q.pg(c.page).root.children.find(x=>x.name==='Ajustada'); q.eq('outra cópia: cor própria',q.fill(o),AZ); q.eq('outra cópia: raio enviado',cantos(o),[15,15,15,15])}),
 // ---- visibilidade, texto desenhado e estrutura
 caso('desenhar um quadro por cima não arranca filho escondido da cópia','upstream 13174','probe',[async q=>{const x=await cena(q,{}); q.find(x.copy,'Ico').hidden=true; await q.settle(); penpot.selection=[]; penpot.viewport.zoomIntoView([q.s(x.copy)]); penpot.viewport.zoom=1; penpot.viewport.center=q.s(x.copy).center; await q.settle(); return {...x,antes:penpot.currentPage.root.children.length}},DESENHA],
  async(q,c)=>{q.ok('quadro foi desenhado',q.pg(c.page).root.children.length!==c.antes||q.pg(c.page).root.children.some(x=>q.kids(x).includes('Base')),q.pg(c.page).root.children.map(x=>x.name)); q.eq('filhos da cópia',q.kids(c.copy),q.kids(c.main)); q.eq('escondido',!!(q.find(c.copy,'Ico')||{}).hidden,true); valido(q,c)}),
 caso('texto ajustado na cópia aparece no desenho, não só nos dados','upstream 8826','probe',async q=>{const x=await cena(q,{}); const b=peca(q,{label:'Salvar tudo'}); const v=q.inst(q.s(x.main).component()); q.find(x.copy,'Label').characters='Salvar tudo'; await q.sync(); const h=async s=>{const u=await q.s(s).export({type:'png',scale:1}); let r=7; for(const n of u) r=(r*31+n)|0; return [u.length,r]}; return {...x,ajustada:await h(x.copy),intacta:await h(v.id),igual:await h(b.id)}},
  async(q,c)=>{q.eq('dado',q.find(c.copy,'Label').characters,'Salvar tudo'); q.ok('desenho diferente do principal',JSON.stringify(c.ajustada)!==JSON.stringify(c.intacta),c.ajustada); q.note('mesmo desenho de uma peça comum com o mesmo texto',JSON.stringify(c.ajustada)===JSON.stringify(c.igual)); q.note('bytes',[c.ajustada[0],c.igual[0]])}),
 estrutura('mudar a ordem dos filhos dentro de uma cópia pela API',(q,c)=>{const l=q.find(c,'Label'); l.setParentIndex(l.parentIndex===0?1:0)}),
 caso('apagar filho dentro de uma cópia pela API: esconde, não corrompe','upstream 10611','probe',async q=>{const x=await cena(q,{}); let erro=''; try{q.find(x.copy,'Ico').remove()}catch(e){erro=String(e).slice(0,160)} await q.settle(); q.s(x.main).borderRadius=15; await q.sync(); return {...x,erro}},
  async(q,c)=>{const i=q.find(c.copy,'Ico'); q.note('erro',c.erro); q.ok('filho continua na cópia',!!i); q.ok('escondido, ou a API recusou',!!c.erro||(!!i&&i.hidden)); q.eq('cópia ainda segue o principal',cantos(q.s(c.copy)),[15,15,15,15]); valido(q,c)}),
 estrutura('tirar filho de dentro de uma cópia pela API',(q,c)=>{q.board({name:'Fora'}).appendChild(q.find(c,'Ico'))})];
return [...ajustes.map(O=>sobre(O)),...FUNDO.map(i=>sobre(ajustes[i].kind?{...ajustes[i],kind:'probe'}:ajustes[i],3,true)),...resto()];
})()
