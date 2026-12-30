"""Compara, por caso, o ultimo resultado na versao antiga (antes de lotes/.troca) com o ultimo na nova (depois). uso: versoes.py [lista]"""
import json,glob,os,sys
Q=os.path.dirname(os.path.abspath(__file__)); T=os.path.getmtime(Q+'/lotes/.troca'); V={},{}
for f in ('s0','s4','s5','s10','s12'):
    for k,v in json.load(open(f'{Q}/resultados/{f}.json')).items(): V[0].setdefault(k,[]).append(v)
for d in sorted(glob.glob(Q+'/lotes/*.json'),key=os.path.getmtime):
    novo=os.path.getctime(d)>T
    for k,v in json.load(open(d))['R'].items(): V[novo].setdefault(k,[]).append(v)
ok=lambda c:c['st']=='OK' and c.get('st_reload','OK')=='OK'
corr,reg,ig=[],[],0
for k in sorted(V[1]):
    a,b=V[0].get(k),V[1][k][-1]
    if not a or ok(a[-1])==ok(b): ig+=1; continue
    F=[[x['n'],x.get('got'),x.get('want')] for x in (b.get('reload') or [])+(b.get('live') or []) if x.get('ok') is False][:3]
    (corr if ok(b) else reg).append(f"{k} [{sum(map(ok,a))}/{len(a)} OK antes] {b['title'][:90]} {json.dumps(F,ensure_ascii=False)[:300] if F else ''}")
print('casos na nova',len(V[1]),'| iguais',ig,'| falhava e passa',len(corr),'| passava e falha',len(reg))
print('\nPASSAVA E FALHA'); print('\n'.join(reg)); print('\nFALHAVA E PASSA'); print('\n'.join(corr))
if len(sys.argv)>1: print(' '.join(l.split()[0] for l in reg))
