#!/usr/bin/env python3
"""rodar.py casos/s1.js [ID ...]  -> resultados/<arquivo>.json
Cada caso: {id,title,hint,kind:'probe'|'control',steps:[fn|string],check:fn}. steps rodam em ordem; string = Python na interface (g=pagina Playwright, say, CTX).
check roda 2x: ao vivo e depois de recarregar o arquivo. So roda em arquivo novo do projeto QA."""
import sys,os,json,time
Q=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,Q)
exec(open(Q+'/../agente/ferramentas/px.py').read())
from mcp import M
PORTA=os.environ.get('QA_PORTA','9001'); W=os.environ.get('QA_W','e1'); AG=Q+f'/abas/{W}/'; SID=None  # sessao de cada trabalhador
def sessao():
    global SID
    o=ui('''
for _ in range(20):
    v=[f.evaluate("(document.getElementById('session-id')||{}).innerText||''") for f in g.frames if f!=g.main_frame]
    v=[re.search(r'\\b[a-z2-7]{10}\\b',x) for x in v]; v=[x.group(0) for x in v if x]
    if v: say(v[0]); break
    g.wait_for_timeout(500)'''.replace('\nfor _','\nimport re\nfor _',1))
    SID=o.strip() if len(o.strip())==10 else None; return SID or o
QJS=open(Q+'/q.js').read()+('q.LENTO=2.5; ' if os.environ.get('QA_LENTO') and 'rapido' not in sys.argv else ''); T='4af8fa17-cddc-8154-8009-2c03e5a2fec0'
API="import json\nH={'Accept':'application/json','Content-Type':'application/json'}; R='http://localhost:"+PORTA+"/api/rpc/command/'\n"
def runx(c):  # como run, mas devolve erro em vez de sair
    for t_ in (0,1):
        if not SID: sessao()
        try: r=M_.call('execute_code',{'code':c,**({'sessionId':SID} if SID else {})})
        except Exception as e: return None,'MCP '+repr(e)[:200]
        if t_==0 and 'not connected' in json.dumps(r)[:600]: sessao(); continue
        break
    if 'result' not in r: return None,json.dumps(r)[:400]
    t=r['result']['content'][0]['text']
    if t.startswith('{'): return json.loads(t).get('result'),None
    return None,t[:700]
M_=m
def novo(nome):
    o=ui(API+f"""
ps=json.loads(g.context.request.get(R+'get-projects?team-id={T}',headers=H).text()); P=[p for p in ps if p['name']=='QA'][0]['id']
F=json.loads(g.context.request.get(R+'get-file?id=6179c491-770b-80d0-8009-2c3b29283101',headers=H).text())['features']
r=g.context.request.post(R+'create-file',headers=H,data=json.dumps({{'projectId':P,'name':{nome!r},'features':F}})); say(json.loads(r.text())['id'])""")
    return o.strip()
def abrir(fid,nome):
    for tent in range(3):
        o=ui(f"""
nova(); g=E['g']; g.goto('http://localhost:{PORTA}/#/workspace?team-id={T}&file-id={fid}'); m=g.get_by_text('MCP', exact=True).first; m.wait_for(timeout=40000); g.wait_for_timeout(1500)
b=g.get_by_text('Connect', exact=True)
for _ in range(5):
    m.click(); g.wait_for_timeout(900); t=[x.strip() for x in g.locator('text=/connect/i').all_inner_texts()]
    if b.count(): b.click(timeout=4000); g.wait_for_timeout(1500); break
    if any('Disconnect' in x for x in t): break
    g.keyboard.press('Escape'); g.wait_for_timeout(1500)
g.keyboard.press('Escape')""",90); sessao()
        for _ in range(12):
            r,e=runx('return penpot.currentFile.name')
            if r==nome: return True
            time.sleep(1)
    raise SystemExit(f'nao abriu {nome}: {r} {e} {o}')
def raw(fid,ids):
    o=ui(API+f"""
f=json.loads(g.context.request.get(R+'get-file?id={fid}',headers=H).text()); A={{i:s for p in f['data']['pagesIndex'].values() for i,s in p['objects'].items()}}; out={{}}
def w(i):
    s=A.get(i)
    if not s or i in out: return
    out[i]={{k:v for k,v in s.items() if k not in('selrect','points','transform','transformInverse','content','positionData')}}
    for c in s.get('shapes') or []: w(c)
for i in {ids!r}: w(i)
say(json.dumps(out))""")
    try: return json.loads(o)
    except Exception: return {}
def ids(x):
    if isinstance(x,str): return [x] if len(x)==36 and x.count('-')==4 else []
    if isinstance(x,dict): return [i for v in x.values() for i in ids(v)]
    if isinstance(x,list): return [i for v in x for i in ids(v)]
    return []
def fase(src,i,cid,corpo,ctx,extra=''):
    return runx("return await (async()=>{"+QJS+f"q.ID={json.dumps(cid)}; {extra} const C=({src})[{i}],ctx={json.dumps(ctx)}; if(!penpot.currentFile.name.startsWith('QA')) throw new Error('arquivo errado: '+penpot.currentFile.name); {corpo} }})()")
def checar(src,i,c,ctx,fid):
    if ctx.get('page'): runx(f"const p=penpot.currentFile.pages.find(p=>p.id==={json.dumps(ctx['page'])}); if(p&&penpot.currentPage.id!==p.id) await penpot.openPage(p,false); await new Promise(r=>setTimeout(r,600))")
    R_=raw(fid,ids(ctx)); r,e=fase(src,i,c['id'],"await C.check(q,ctx); return q.out",ctx,"q.RAW="+json.dumps(R_)+";")
    return (r if r is not None else [{'n':'ERRO no check','ok':False,'got':e}])
def st(o): return 'ERRO' if any(x['n'].startswith('ERRO') for x in o) else 'FALHA' if any(x['ok'] is False for x in o) else 'OK'
def carregar(base):
    src=open(Q+f'/casos/{base}.js').read().strip().rstrip(';'); return src
def executar(base,quais):
    """executa um lote (lista de ids; vazio = todos), grava lotes/<base>-<hora>.json e passa ao verificador"""
    src=carregar(base); nome=f'QA {base} {time.strftime("%H%M%S")} {W}'; fid=novo(nome); abrir(fid,nome); t0=time.time()
    L,e=runx("return ("+src+").map(c=>({id:c.id,title:c.title,hint:c.hint,kind:c.kind,steps:c.steps.map(s=>typeof s==='string'?s:null)}))")
    if e: raise SystemExit(f'{base}: arquivo de casos invalido: '+e)
    lote=[(i,c) for i,c in enumerate(L) if not quais or c['id'] in quais]; R={}
    for i,c in lote:
        t=time.time(); ctx={}; err=None
        for j,sp in enumerate(c['steps']):
            if sp is None:
                r,err=fase(src,i,c['id'],f"q.nx={j*3000}; const r=await C.steps[{j}](q,ctx); const X=Object.assign(ctx,r||{{}}); if(!X.page) X.page=penpot.currentPage.id; return X",ctx)
                if r: ctx=r
            else:
                o=ui('CTX='+repr(ctx)+'\n'+sp,90); err='UI '+o if 'ERRO ' in o or 'TEMPO ESGOTADO' in o else None; ctx['ui'+str(j)]=o[:1500]
            if err: break
        runx("try{await penpot.waitForSave(20000)}catch(e){} return 1")
        o=[{'n':'ERRO na montagem','ok':False,'got':err}] if err else checar(src,i,c,ctx,fid)
        sv,_=runx("try{await penpot.waitForSave(20000); return 'ok'}catch(e){return String(e.code||e)}")
        if sv!='ok': o.append({'n':'salvar no servidor','ok':False,'got':sv,'want':'ok'})
        R[c['id']]={'id':c['id'],'title':c['title'],'hint':c.get('hint'),'kind':c['kind'],'i':i,'ctx':ctx,'live':o,'st':st(o),'seg':round(time.time()-t,1),'arquivo':nome,'fid':fid,'quando':time.time()}
        print(c['id'],st(o),f"{time.time()-t:.0f}s",c['title'],'' if st(o)=='OK' else json.dumps([x for x in o if x['ok'] is False][:4],ensure_ascii=False)[:420],flush=True)
    ui('nova()'); n=f'{base}-{time.strftime("%H%M%S")}-{W}.json'
    json.dump({'base':base,'fid':fid,'nome':nome,'R':R},open(Q+'/lotes/'+n+'.tmp','w'),ensure_ascii=False,indent=1); os.rename(Q+'/lotes/'+n+'.tmp',Q+'/verificar/'+n)
    print(f'LOTE {base} {len(lote)} casos em {time.time()-t0:.0f}s ({W})',flush=True)
def verificar(n):
    d=json.load(open(Q+'/verificar/'+n)); src=carregar(d['base']); abrir(d['fid'],d['nome']); time.sleep(1.5)
    for cid,r in d['R'].items():
        if r['st']=='ERRO': continue
        o=checar(src,r['i'],r,r['ctx'],d['fid']); r.update(reload=o,st_reload=st(o))
        if st(o)!=r['st']: print('  apos recarregar',cid,r['st'],'->',st(o),json.dumps([x for x in o if x['ok'] is False][:3],ensure_ascii=False)[:300],flush=True)
    ui('nova()'); json.dump(d,open(Q+'/lotes/'+n,'w'),ensure_ascii=False,indent=1); os.remove(Q+'/verificar/'+n); print('CONFERIDO',n,flush=True)
if __name__=='__main__': (verificar(sys.argv[2]) if sys.argv[1]=='-v' else executar(os.path.basename(sys.argv[1]).replace('.js',''),set(sys.argv[2:])))
