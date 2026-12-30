// Helpers dos casos. Tudo em `q`. Rodam dentro do execute_code do Penpot.
const wt=n=>new Promise(r=>setTimeout(r,n));
const R4=['borderRadiusTopLeft','borderRadiusTopRight','borderRadiusBottomRight','borderRadiusBottomLeft'];
const PAD=['paddingTop','paddingRight','paddingBottom','paddingLeft'];
const q={wt,R4,PAD,L:penpot.library.local,out:[],RAW:{},
 // ---- registro de resultado
 eq(n,got,want,tol){const a=typeof got==='number'&&typeof want==='number'?Math.abs(got-want)<=(tol??(Math.abs(want)<=1?0.011:0.6)):JSON.stringify(got)===JSON.stringify(want); q.out.push({n,ok:a,got,want}); return a},
 ok(n,cond,info){q.out.push({n,ok:!!cond,got:info??!!cond,want:true}); return !!cond},
 note(n,v){q.out.push({n,ok:null,got:v})}, // informativo, nao decide
 // ---- espera
 async settle(ms){ try{await penpot.waitForLayoutUpdate(20000)}catch(e){q.note('waitForLayoutUpdate',String(e))} await wt((ms??700)*(q.LENTO||1))},
 async sync(){await q.settle(1500)}, // depois de mexer num principal, na mesma pagina
 async syncOff(){await q.settle(6500)}, // copias em outra pagina
 // ---- paginas e busca
 async newPage(suffix){const p=penpot.createPage(); p.name=q.ID+(suffix?' '+suffix:''); await penpot.openPage(p,false); await wt(250); return p},
 pg(id){return penpot.currentFile.pages.find(p=>p.id===id)},
 async open(id){const p=typeof id==='string'?q.pg(id):id; if(penpot.currentPage.id!==p.id){await penpot.openPage(p,false); await wt(500)} return p},
 s(id){if(typeof id!=='string') return id; for(const p of penpot.currentFile.pages){const x=p.getShapeById(id); if(x) return x} return null},
 walk(s,fn,d=0){fn(s,d); for(const c of s.children||[]) q.walk(c,fn,d+1)},
 find(s,name){let r=null; q.walk(q.s(s),x=>{if(!r&&x.name===name) r=x}); return r}, // primeiro descendente (ou o proprio) com o nome
 path(s,...names){let r=q.s(s); for(const n of names){r=(r.children||[]).find(c=>c.name===n); if(!r) return null} return r},
 kids(s){return (q.s(s).children||[]).map(c=>c.name)},
 // ---- criacao
 board(o={}){const b=penpot.createBoard(); b.name=o.name||'Box'; b.x=o.x??q.nx; b.y=o.y??0; if(o.x===undefined&&!o.parent) q.nx+=400; b.resize(o.w||100,o.h||60); b.fills=o.fill===null?[]:[{fillColor:o.fill||'#cccccc',fillOpacity:1}]; b.clipContent=false;
  if(o.stroke) b.strokes=[{strokeColor:o.stroke,strokeOpacity:1,strokeStyle:'solid',strokeWidth:o.sw??1,strokeAlignment:'inner'}]; if(o.radius!==undefined) b.borderRadius=o.radius;
  if(o.parent) o.parent.appendChild(b); if(o.flex) q.flex(b,o.flex); if(o.item) q.item(b,o.item); return b}, nx:0,
 flex(b,f){const l=b.flex||b.addFlexLayout(); l.dir=f.dir||'row'; l.alignItems=f.align||'center'; l.justifyContent=f.justify||'start'; l.wrap=f.wrap?'wrap':'nowrap'; const g=f.gap??0; l.rowGap=Array.isArray(g)?g[0]:g; l.columnGap=Array.isArray(g)?g[1]:g; const p=f.pad??0,P=Array.isArray(p)?p:[p,p,p,p]; [l.topPadding,l.rightPadding,l.bottomPadding,l.leftPadding]=P; l.horizontalSizing=f.h||'auto'; l.verticalSizing=f.v||'auto'; return l},
 item(s,o){const l=s.layoutChild; if(o.h) l.horizontalSizing=o.h; if(o.v) l.verticalSizing=o.v; for(const k of ['minWidth','maxWidth','minHeight','maxHeight','topMargin','rightMargin','bottomMargin','leftMargin','alignSelf','absolute','zIndex']) if(o[k]!==undefined) l[k]=o[k]; return l},
 rect(o={}){const r=penpot.createRectangle(); r.name=o.name||'Rect'; r.resize(o.w||20,o.h||20); r.fills=[{fillColor:o.fill||'#888888',fillOpacity:1}]; if(o.parent) o.parent.appendChild(r); return r},
 text(chars,o={}){const t=penpot.createText(chars); t.name=o.name||'Label'; t.growType=o.grow||'auto-width'; t.fontSize=String(o.size||14); t.fills=[{fillColor:o.fill||'#111111',fillOpacity:1}]; if(o.parent) o.parent.appendChild(t); return t},
 comp(name,board){board.name=name; const c=q.L.createComponent([board]); c.name=name; return c}, // devolve LibraryComponent; principal = c.mainInstance()
 inst(c,parent,o={}){const i=c.instance(); if(parent) q.s(parent).appendChild(i); else {i.x=o.x??q.nx; i.y=o.y??0; q.nx+=400} return i},
 // variantes: props ['State'], linhas [[['Default'],board],...] -> {box, get(...vals)=>component}
 async variants(name,props,rows){const mains=rows.map(([v,b])=>[v,q.comp(name,b).mainInstance()]); await wt(300); const box=penpot.createVariantFromComponents(mains.map(m=>m[1])); await wt(500); box.name=name; const V=box.variants; while(V.properties.length<props.length) V.addProperty(); props.forEach((p,i)=>V.renameProperty(i,p)); await wt(200);
  for(const [v,m] of mains){const c=q.s(m.id).component(); v.forEach((x,i)=>c.setVariantProperty(i,x)); await wt(60)} await wt(400); return {box:box.id,main:Object.fromEntries(mains.map(([v,m])=>[v.join('/'),m.id]))}},
 button(o={}){const b=q.board({name:o.name||'Button',parent:o.parent,fill:o.fill||'#3366ff',radius:6,flex:{gap:4,pad:[6,12,6,12]}}); q.text(o.label||'Button',{parent:b,fill:'#ffffff'}); return b}, // Button > Label
 // ---- tokens (conjunto do caso, sempre ativo; nomes sempre com prefixo do caso via q.T)
 set(name){const n=(name||'base')+'-'+q.ID; let s=q.L.tokens.sets.find(x=>x.name===n); if(!s){s=q.L.tokens.addSet({name:n,active:true}); s=q.L.tokens.sets.find(x=>x.name===n)||s; if(!s.active) s.toggleActive()} return s},
 T(n){return (q.ID+'.'+n).toLowerCase()}, // nome real do token
 async tok(type,n,value,set){const s=set||q.set(); s.addToken({type,name:q.T(n),value:String(value)}); await wt(120); return q.t(n,s)},
 t(n,set){for(const s of set?[set]:q.L.tokens.sets){const t=s.tokens.find(t=>t.name===q.T(n)); if(t) return t} return null},
 async apply(shape,n,props){const s=q.s(shape),t=q.t(n); const miss=props.filter(p=>(s.tokens||{})[p]!==t.name); if(miss.length) s.applyToken(t,miss); await wt(250)}, // nunca alterna
 tk(shape,p){return (q.s(shape).tokens||{})[p]},
 // muda valor e propaga (token.value sozinho nao propaga: defeito conhecido) -> liga/desliga o conjunto
 async setTok(n,value,set){const s=set||q.set(),t=q.t(n,s); t.value=String(value); await wt(300); s.toggleActive(); await wt(700); q.set(s.name.replace('-'+q.ID,'')); const z=q.L.tokens.sets.find(x=>x.id===s.id); if(!z.active) z.toggleActive(); await q.settle(1500)},
 // ---- leitura
 fill(s){const f=(q.s(s).fills||[])[0]; return f&&f.fillColor}, stroke(s){const f=(q.s(s).strokes||[])[0]; return f&&[f.strokeColor,f.strokeWidth]},
 pads(s){const f=q.s(s).flex; return [f.topPadding,f.rightPadding,f.bottomPadding,f.leftPadding]}, gaps(s){const f=q.s(s).flex; return [f.rowGap,f.columnGap]}, size(s){const x=q.s(s); return [+x.width.toFixed(1),+x.height.toFixed(1)]},
 touched(id){const r=q.RAW[typeof id==='string'?id:id.id]; return r?(r.touched||[]).filter(t=>!t.startsWith('swap-slot')).sort():undefined}, // SO na fase check; id precisa estar em ctx
 raw(id){return q.RAW[typeof id==='string'?id:id.id]}, // atributos crus do get-file (SO na fase check)
 valid(){const mine=new Set(); for(const p of penpot.currentFile.pages) if(p.name.startsWith(q.ID)) q.walk(p.root,x=>mine.add(x.id)); const mp=new Set(penpot.currentFile.pages.filter(p=>p.name.startsWith(q.ID)).map(p=>p.id));
  const all=penpot.currentFile.validate(), e=all.filter(x=>{const i=x.shapeId||(x.shape&&x.shape.id),g=x.pageId||(x.page&&x.page.id); return (!i&&!g)||mine.has(i)||mp.has(g)}); if(all.length!==e.length) q.note('erros de outros casos',all.length-e.length); q.eq('file.validate()',e.length,0); if(e.length) q.note('erros',e.slice(0,4).map(x=>x.code+': '+(x.hint||'')))},
};
