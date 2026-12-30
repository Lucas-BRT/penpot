#!/usr/bin/env python3
"""rodarp.py PORTA SUITE[,SUITE...] [-f FILAS] [ID ...] : bateria da API sem o servidor MCP, direto no navegador compartilhado (ws 9377), em filas paralelas.
Primeiro passe com esperas curtas (LENTO=0.05: a propagacao leva ~55 ms e waitForLayoutUpdate avisa o fim); o que nao passa repete com as esperas originais, e vale essa repeticao. -d = so devagar.
Mesmos casos de casos/*.js e mesmo criterio de rodar.py (ao vivo e depois de recarregar). Saida: resultados-PORTA/SUITE.json"""
import sys, os, json, time, subprocess  # rodar com: uv run -q --no-project --with playwright python -I rodarp.py ...
Q = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, Q + '/e2e')
UI = "import re\n"
def muda_arquivo(passos): return any(p and ('goto(' in p or 'abrir(' in p or 'reload(' in p) for p in passos)
def livre(): return next(int(l.split()[1]) // 1024 for l in open('/proc/meminfo') if l.startswith('MemAvailable'))
def ids(x):
    if isinstance(x, str): return [x] if len(x) == 36 and x.count('-') == 4 else []
    return [i for v in (x.values() if isinstance(x, dict) else x if isinstance(x, list) else []) for i in ids(v)]
def st(o): return 'ERRO' if any(x['n'].startswith('ERRO') for x in o) else 'FALHA' if any(x['ok'] is False for x in o) else 'OK'
def trabalha(porta, saida, lista):
    import base, tempfile, shutil
    base.QJS = f"const LENTO={os.environ.get('QA_LENTO', '1')}; penpot.flags.naturalChildOrdering=true; penpot.flags.throwValidationErrors=true;\n" + (base.QJS if os.environ.get('QA_LENTO', '1') == '1' else base.QJS.replace('const wt=n=>new Promise(r=>setTimeout(r,n));', 'const wt=n=>new Promise(r=>setTimeout(r,Math.max(20,n*LENTO)));').replace("await wt((ms??700)*(q.LENTO||1))", "await wt(ms??700); await penpot.waitForLayoutUpdate(20000)"))  # como o servidor MCP faz
    w = 'p%d' % os.getpid(); dw = tempfile.mkdtemp() + '/' + w; os.makedirs(dw); os.chdir(dw)  # os casos de biblioteca acham o arquivo do lote por 'QA s8 ... <pasta atual>'
    T0 = time.time(); e = base.E2E(porta, 'api'); R = {}; SRC = {}
    def nome(b): e.g.request.post(e.R + 'rename-file', headers=base.H, data=json.dumps({'id': e.fid, 'name': f'QA {b} {time.strftime("%H%M%S")} {w}'}))
    def src(b): return SRC.setdefault(b, open(Q + f'/casos/{b}.js').read().strip().rstrip(';'))
    def fase(b, i, cid, corpo, ctx, extra=''): return e.js(f"{extra} const C=({src(b)})[{i}],ctx={json.dumps(ctx)}; {corpo}", cid)
    RAP = os.environ.get('QA_LENTO', '1') != '1'; CACHE = {}
    def raw(quais):
        A = CACHE.get('A') or {i: s for p in e.get('get-file?id=' + e.fid)['data']['pagesIndex'].values() for i, s in p['objects'].items()}; out = {}
        if RAP: CACHE['A'] = A
        def w(i):
            s = A.get(i)
            if not s or i in out: return
            out[i] = {k: v for k, v in s.items() if k not in ('selrect', 'points', 'transform', 'transformInverse', 'content', 'positionData')}
            for c in s.get('shapes') or []: w(c)
        for i in quais: w(i)
        return out
    def checa(b, i, cid, ctx):
        try:
            if ctx.get('page'): e.js(f"const p=penpot.currentFile.pages.find(p=>p.id==={json.dumps(ctx['page'])}); if(p&&penpot.currentPage.id!==p.id) await penpot.openPage(p,false); await new Promise(r=>setTimeout(r,600))")
            return fase(b, i, cid, "await C.check(q,ctx); return q.out", ctx, "q.RAW=" + json.dumps(raw(ids(ctx))) + ";")
        except Exception as x: return [{'n': 'ERRO no check', 'ok': False, 'got': str(x)[:400]}]
    try:
        for b, i, cid, tit, kind, passos in lista:
            t = time.time(); ctx = {}; err = None; nome(b)
            for j, sp in enumerate(passos):
                try:
                    if sp is None: ctx = fase(b, i, cid, f"q.nx={j*3000}; const r=await C.steps[{j}](q,ctx); const X=Object.assign(ctx,r||{{}}); if(!X.page) X.page=penpot.currentPage.id; return X", ctx) or ctx
                    else:
                        d = []; exec(sp.replace('localhost:9001', 'localhost:' + porta), {'g': e.g, 'CTX': ctx, 'say': lambda *a: d.append(' '.join(map(str, a))), 'json': json, 'time': time, 'E': {'g': e.g}}); ctx['ui%d' % j] = '\n'.join(d)[:1500]
                except Exception as x: err = ('' if sp is None else 'UI ') + str(x)[:400]; break
            if RAP and not muda_arquivo(passos):  # monta todos; grava, confere e recarrega uma vez so, no fim
                R[cid] = {'suite': b, 'id': cid, 'title': tit, 'kind': kind, 'i': i, 'ctx': ctx, 'err': err, 'seg': round(time.time() - t, 1)}; continue
            salvo = []; CACHE.clear()
            try: e.js("await penpot.waitForSave(20000)")  # antes de checar: q.touched le o que o servidor gravou
            except Exception as x: salvo = [{'n': 'salvar no servidor', 'ok': False, 'got': str(x)[:200], 'want': 'ok'}]
            o = ([{'n': 'ERRO na montagem', 'ok': False, 'got': err}] if err else checa(b, i, cid, ctx)) + salvo
            r = R[cid] = {'suite': b, 'id': cid, 'title': tit, 'kind': kind, 'i': i, 'ctx': ctx, 'live': o, 'st': st(o), 'seg': round(time.time() - t, 1)}
            print(cid, r['st'], f"{r['seg']:.0f}s", tit, '' if r['st'] == 'OK' else json.dumps([x for x in o if x['ok'] is False][:4], ensure_ascii=False)[:420], flush=True)
        T_ = [time.time()]; pend = [r for r in R.values() if 'st' not in r]
        if pend:
            salvo = []; CACHE.clear()
            try: e.js("await penpot.waitForSave(30000)")
            except Exception as x: salvo = [{'n': 'salvar no servidor', 'ok': False, 'got': str(x)[:200], 'want': 'ok'}]
            for r in pend:
                er = r.pop('err'); o = ([{'n': 'ERRO na montagem', 'ok': False, 'got': er}] if er else checa(r['suite'], r['i'], r['id'], r['ctx'])) + salvo; r.update(live=o, st=st(o))
                print(r['id'], r['st'], f"{r['seg']:.0f}s", r['title'], '' if r['st'] == 'OK' else json.dumps([x for x in o if x['ok'] is False][:4], ensure_ascii=False)[:420], flush=True)
        T_.append(time.time()); CACHE.clear(); e.abre()
        for cid, r in R.items():
            if r['st'] == 'ERRO': continue
            o = checa(r['suite'], r['i'], cid, r['ctx']); r.update(reload=o, st_reload=st(o))
            if st(o) != r['st']: print('  apos recarregar', cid, r['st'], '->', st(o), json.dumps([x for x in o if x['ok'] is False][:3], ensure_ascii=False)[:300], flush=True)
        T_.append(time.time()); print(f'  lote de {len(R)}: montar {T_[0]-T0:.0f}s, conferir {T_[1]-T_[0]:.0f}s, recarregar e conferir {T_[2]-T_[1]:.0f}s', flush=True)
    finally: json.dump(R, open(saida, 'w'), ensure_ascii=False); e.fecha(); os.chdir('/'); shutil.rmtree(os.path.dirname(dw))
def lista(porta, suites, quais):
    from base import E2E
    e = E2E(porta, 'api lista'); L = []
    for b in suites:
        s = open(Q + f'/casos/{b}.js').read().strip().rstrip(';')
        for i, c in enumerate(e.js(f"return ({s}).map(c=>({{id:c.id,title:c.title,kind:c.kind,steps:c.steps.map(s=>typeof s==='string'?s:null)}}))")):
            if not quais or c['id'] in quais: L.append([b, i, c['id'], c['title'], c['kind'], c['steps']])
    e.fecha(); return L
if __name__ == '__main__':
    if sys.argv[1] == '-w': trabalha(sys.argv[2], sys.argv[4], json.load(open(sys.argv[3]))); sys.exit()
    a = sys.argv[1:]; n = 4
    if '-f' in a: k = a.index('-f'); n = int(a[k + 1]); del a[k:k + 2]
    dev = '-d' in a; a = [x for x in a if x != '-d']
    porta, suites, quais = a[0], a[1].split(','), set(a[2:]); D = Q + f'/resultados-{porta}'; os.makedirs(D + '/.l', exist_ok=True); t0 = time.time()
    L = lista(porta, suites, quais); R = {}; falhou = []; tag = str(os.getpid())
    def passe(L, lento, T):
        lotes = [L[k:k + T] for k in range(0, len(L), T)]; vivos = []; fila = list(enumerate(lotes)); env = dict(os.environ, QA_LENTO=str(lento))
        while fila or vivos:
            while fila and len(vivos) < n and (not vivos or livre() > 2600):
                k, l = fila.pop(0); p = f'{D}/.l/{tag}-{lento}-{k}'; json.dump(l, open(p + '.in', 'w')); vivos.append((p, l, time.time(), subprocess.Popen([sys.executable, '-I', '-u', __file__, '-w', porta, p + '.in', p + '.out'], stderr=open(p + '.err', 'w'), env=env)))
            time.sleep(.2)
            for v in list(vivos):
                if v[3].poll() is None and time.time() - v[2] < max(300 if lento < 1 else 600, len(v[1]) * (12 if v[1][0][0] != 's8' else 150)): continue
                if v[3].poll() is None: v[3].kill()
                vivos.remove(v); p = v[0]
                if os.path.exists(p + '.out'): R.update(json.load(open(p + '.out')))
                for c in v[1]:
                    if c[2] not in R: print('INCOMPLETO', c[2], [l for l in open(p + '.err').read().splitlines() if 'cookie' not in l.lower()][-1:], flush=True)
                for x in ('.in', '.out', '.err'): os.path.exists(p + x) and os.remove(p + x)
    ruim = lambda c: c[2] not in R or R[c[2]]['st'] != 'OK' or R[c[2]].get('st_reload', 'OK') != 'OK'
    if not dev:
        passe(L, .05, 25); t1 = time.time(); rep = [c for c in L if ruim(c)]; print(f'--- passe rapido {t1-t0:.0f}s; repetindo devagar {len(rep)} de {len(L)}', flush=True)
        for c in rep: R.pop(c[2], None)
    else: rep = L
    if rep: passe(rep, 1, 8)
    falhou = [c[2] for c in L if c[2] not in R]
    f = f'{D}/tudo.json'; J = json.load(open(f)) if os.path.exists(f) else {}; J.update(R); json.dump(J, open(f, 'w'), ensure_ascii=False, indent=1)
    c = {}; [c.__setitem__(r['st'], c.get(r['st'], 0) + 1) for r in R.values()]; print(f'FIM {len(R)}/{len(L)} casos em {time.time()-t0:.0f}s', c, 'faltaram', falhou)
