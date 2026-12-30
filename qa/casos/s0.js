[
{id:'S0-01',title:'controle: padding do principal chega na copia',hint:'controle',kind:'control',
 steps:[async(q)=>{const p=await q.newPage(); const c=q.comp('Button',q.button()); const i=q.inst(c); await q.settle(); c.mainInstance().flex.leftPadding=20; c.mainInstance().fills=[{fillColor:'#ff0000',fillOpacity:1}]; await q.sync(); return {page:p.id,main:c.mainInstance().id,copy:i.id}}],
 check:async(q,c)=>{q.eq('padding',q.pads(c.copy),[6,12,6,20]); q.eq('cor',q.fill(c.copy),'#ff0000'); q.eq('sem override',q.touched(c.copy),[]); q.valid()}},
{id:'S0-02',title:'conhecido: nome do token de gap nao chega na copia',hint:'auditoria #known1',kind:'probe',
 steps:[async(q)=>{const p=await q.newPage(); await q.tok('spacing','g',10); const c=q.comp('Button',q.button()); const i=q.inst(c); await q.settle(); await q.apply(c.mainInstance(),'g',['columnGap']); await q.sync(); return {page:p.id,main:c.mainInstance().id,copy:i.id}}],
 check:async(q,c)=>{q.eq('valor',q.gaps(c.copy)[1],10); q.eq('token',q.tk(c.copy,'columnGap'),q.T('g'))}},
{id:'S0-03',title:'conhecido: applyToken repetido remove o token',hint:'upstream 13736',kind:'probe',
 steps:[async(q)=>{const p=await q.newPage(); const t=await q.tok('borderRadius','r',8); const b=q.board(); b.applyToken(t,q.R4); await q.wt(300); b.applyToken(t,q.R4); await q.wt(300); return {page:p.id,b:b.id}}],
 check:async(q,c)=>q.eq('token continua',q.tk(c.b,'borderRadiusTopLeft'),q.T('r'))},
{id:'S0-04',title:'controle: token muda, principal e copia mudam',hint:'controle',kind:'control',
 steps:[async(q)=>{const p=await q.newPage(); await q.tok('color','c','#112233'); const c=q.comp('Button',q.button()); await q.apply(c.mainInstance(),'c',['fill']); const i=q.inst(c); await q.sync(); await q.setTok('c','#aabbcc'); return {page:p.id,main:c.mainInstance().id,copy:i.id}}],
 check:async(q,c)=>{q.eq('principal',q.fill(c.main),'#aabbcc'); q.eq('copia',q.fill(c.copy),'#aabbcc'); q.eq('token',q.tk(c.copy,'fill'),q.T('c')); q.eq('sem override',q.touched(c.copy),[])}},
{id:'S0-05',title:'controle: variantes, troca, desfazer pela interface',hint:'controle',kind:'control',
 steps:[async(q)=>{const p=await q.newPage(); const v=await q.variants('Btn',['State'],[[['Default'],q.button()],[['Hover'],q.button({fill:'#00aa00'})]]); const i=q.inst(q.s(v.main.Default).component()); await q.settle(); i.switchVariant(0,'Hover'); await q.settle(); return {page:p.id,v,copy:i.id,cor:q.fill(p.root.children.find(x=>x.isComponentCopyInstance()))}},
 "g.keyboard.press('Control+z'); g.wait_for_timeout(2500)"],
 check:async(q,c)=>{q.eq('trocou',c.cor,'#00aa00'); const i=q.pg(c.page).root.children.find(x=>x.isComponentCopyInstance()); q.eq('desfeito',i&&q.fill(i),'#3366ff'); q.valid()}}
]
