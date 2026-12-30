import json,glob,os,sys
Q=os.path.dirname(os.path.abspath(__file__)); A={}
for f in('s0','s4','s5','s10','s12'):
    for k,v in json.load(open(f'{Q}/resultados/{f}.json')).items(): A.setdefault(k,[]).append(v)
for d in sorted(glob.glob(Q+'/lotes/*.json'),key=os.path.getmtime):
    for k,v in json.load(open(d))['R'].items(): v['lote']=os.path.basename(d); A.setdefault(k,[]).append(v)
if __name__=='__main__':
    json.dump(A,open(Q+'/resultados/tudo.json','w'),ensure_ascii=False)
    for k in sorted(A):
        v=A[k][0]
        if v['st']=='OK' and v.get('st_reload','OK')=='OK': continue
        if len(sys.argv)>1 and not any(k.startswith(p+'-') for p in sys.argv[1:]): continue
        F=[x for x in v['live'] if x['ok'] is False] or [x for x in v.get('reload',[]) if x['ok'] is False]
        print(k,v['kind'][0],'|',v.get('hint'),'|',v['title'],'|',json.dumps([[x['n'],x.get('got'),x.get('want')] for x in F[:3]],ensure_ascii=False)[:250],'|',v['st'][0]+(v.get('st_reload') or '-')[0])
