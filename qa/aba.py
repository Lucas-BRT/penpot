# aba.py NOME : uma aba (contexto proprio) do navegador compartilhado; executa abas/NOME/cmd.py com `g`. nova() fecha a aba atual e abre outra.
import os,sys,time; Q=os.path.dirname(os.path.abspath(__file__)); os.chdir(Q+'/abas/'+sys.argv[1])
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.firefox.connect('ws://127.0.0.1:9377/qa-local'); E={}
    def nova():
        if E.get('g'): E['g'].context.close()
        c=b.new_context(storage_state=Q+'/../agente/estado.json',viewport={'width':1600,'height':900}); E['g']=c.new_page()
    nova(); print('pronto',flush=True)
    while True:
        try: E['g'].wait_for_timeout(100)
        except Exception: time.sleep(.1)
        if os.path.exists('cmd.py'):
            code=open('cmd.py').read(); os.remove('cmd.py'); out=[]
            try: exec(code,{'g':E['g'],'nova':nova,'E':E,'say':lambda *a: out.append(' '.join(map(str,a)))})
            except Exception as e: out.append('ERRO '+repr(e)[:500])
            open('cmd.tmp','w').write('\n'.join(out)); os.rename('cmd.tmp','cmd.out')
