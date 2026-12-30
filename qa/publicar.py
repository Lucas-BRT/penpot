"""Abre as issues que faltam no fork, na ordem do catalogo, e guarda id provisorio -> numero em issues.json."""
import json,os,subprocess,time,re
from bugs import B,M,corpo
R='Lucas-BRT/penpot'; I=json.load(open('issues.json')) if os.path.exists('issues.json') else {}
E={x['title']:x['number'] for x in json.loads(subprocess.check_output(['gh','issue','list','-R',R,'--state','all','--limit','200','--json','title,number']))}
for x in B:
    if x['id'] in I: continue
    if x['en'] in E: I[x['id']]=E[x['en']]
    else:
        u=subprocess.run(['gh','issue','create','-R',R,'--title',x['en'],'--label','bug','--body-file','-'],input=corpo(x),text=True,capture_output=True)
        if u.returncode: print('ERRO',x['id'],u.stderr[:200]); break
        I[x['id']]=int(re.search(r'/issues/(\d+)',u.stdout)[1]); time.sleep(1.5)
    json.dump(I,open('issues.json','w')); print(M[x['id']],'->',I[x['id']],flush=True)
