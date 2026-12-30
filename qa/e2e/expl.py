import sys; sys.path.insert(0,'/home/lucasbrt/Projects/penpot-local/qa/e2e')
from base import *
e=E2E(9001,'e2e explora'); g=e.g
try:
    r=e.js("""await q.newPage(); await q.tok('spacing','sp',12); await q.tok('fontSizes','fs',22); await q.tok('color','ink','#00aa00');
const c=q.comp('Btn',q.button({label:'Ok'})); const i=q.inst(c); await q.settle(); return {main:c.mainInstance().id,copy:i.id,label:q.find(c.mainInstance().id,'Label').id}""")
    e.sel(r['main']); print(sorted(set(x for x in e.lado.locator('[title]').evaluate_all('l=>l.map(x=>x.title)'))))
    print(sorted(set(x for x in e.lado.locator('[aria-label]').evaluate_all('l=>l.map(x=>x.getAttribute("aria-label"))')))); e.foto('x1')
    e._token('base-S11','spacing','s11.sp').click(button='right'); g.wait_for_timeout(500); M=g.get_by_test_id('tokens-context-menu-for-token'); print(repr(M.inner_text())); e.foto('x2'); g.keyboard.press('Escape'); e.camadas()
    e.sel(r['copy']); print(sorted(set(x for x in e.lado.locator('[title]').evaluate_all('l=>l.map(x=>x.title)')))[:60]); print(g.locator('[data-testid^=section-]').count())
    e.sel(r['label']); print(sorted(set(x for x in e.lado.locator('[aria-label]').evaluate_all('l=>l.map(x=>x.getAttribute("aria-label"))')))); e.foto('x3')
finally: e.fecha()
