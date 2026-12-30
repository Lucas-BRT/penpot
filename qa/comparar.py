"""Compara a 1a execucao de cada caso com a ultima (repeticao isolada, espera 2,5x)."""
import json; from juntar import A
st=lambda c:('OK' if c['st']=='OK' and c.get('st_reload','OK')=='OK' else 'x')+'  '+c['st']+'/'+str(c.get('st_reload'))
rep=[k for k in sorted(A) if len(A[k])>1]; ig=0
for k in rep:
    a,b=A[k][0],A[k][-1]
    if st(a)==st(b): ig+=1; continue
    print(k,st(a)[3:],'->',st(b)[3:],'|',a['title'][:80],'|',json.dumps([[x['n'],x.get('got'),x.get('want')] for x in (b.get('reload') or b.get('live') or []) if x.get('ok') is False],ensure_ascii=False)[:240])
print('repetidos',len(rep),'iguais',ig)
