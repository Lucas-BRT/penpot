#!/usr/bin/env python3
"""E2E (Playwright) da correcao: token de espacamento em UM lado do padding/margem.
Uso: uv run --no-project --with playwright python padding.py [porta] [--esperar-falha]
9001 = nosso frontend, 9002 = oficial. Mesmo backend; cada execucao usa um arquivo novo no projeto QA.
Confere o que o usuario ve: posicao real no layout, os 4 campos da barra lateral e o mesmo depois de recarregar."""
import sys, os, json, time
from playwright.sync_api import sync_playwright
PORTA = next((a for a in sys.argv[1:] if a.isdigit()), '9001'); FALHA = '--esperar-falha' in sys.argv
Q = os.path.dirname(os.path.abspath(__file__)) + '/..'; B = f'http://localhost:{PORTA}'
T = '4af8fa17-cddc-8154-8009-2c03e5a2fec0'; REF = '6179c491-770b-80d0-8009-2c3b29283101'
H = {'Accept': 'application/json', 'Content-Type': 'application/json'}
MONTA = r"""
const L = penpot.library.local, wait = ms => new Promise(r => setTimeout(r, ms));
L.tokens.addSet({name: 'e2e', active: true}); await wait(300);
const set = () => L.tokens.sets.find(s => s.name === 'e2e'); if (!set().active) set().toggleActive();
set().addToken({type: 'spacing', name: 'e2e.space', value: '40'}); await wait(500);
const tok = set().tokens.find(t => t.name === 'e2e.space');
const mk = (name, y) => { const b = penpot.createBoard(); b.name = name; b.x = 100; b.y = y; b.resize(300, 200);
  const f = b.addFlexLayout(); f.dir = 'row'; f.horizontalSizing = 'auto'; f.verticalSizing = 'auto'; f.topPadding = f.rightPadding = f.bottomPadding = f.leftPadding = 10;
  const r = penpot.createRectangle(); r.name = name + '-item'; r.resize(100, 50); b.appendChild(r); return [b, r]; };
const out = {}; 
for (const [i, side] of ['Left', 'Bottom', 'Right', 'Top'].entries()) { const [b] = mk('pad' + side, 100 + i * 250); await wait(400); b.applyToken(tok, ['padding' + side]); out[side] = b.id; }
const [c] = mk('control', 1200); await wait(400); c.applyToken(tok, ['paddingTop', 'paddingRight', 'paddingBottom', 'paddingLeft']);
await wait(2500);
"""
LE = r"""
const all = penpot.currentPage.findShapes(); const res = {};
for (const n of ['padLeft', 'padBottom', 'padRight', 'padTop', 'control']) { const b = all.find(s => s.name === n), r = all.find(s => s.name === n + '-item');
  res[n] = {w: Math.round(b.width), h: Math.round(b.height), dx: Math.round(r.x - b.x), dy: Math.round(r.y - b.y), p: [b.flex.topPadding, b.flex.rightPadding, b.flex.bottomPadding, b.flex.leftPadding]}; }
"""
# largura = esq + 100 + dir; altura = cima + 50 + baixo
QUER = {'padLeft': dict(w=150, h=70, dx=40, dy=10, p=[10, 10, 10, 40]), 'padBottom': dict(w=120, h=100, dx=10, dy=10, p=[10, 10, 40, 10]),
        'padRight': dict(w=150, h=70, dx=10, dy=10, p=[10, 40, 10, 10]), 'padTop': dict(w=120, h=100, dx=10, dy=40, p=[40, 10, 10, 10]),
        'control': dict(w=180, h=130, dx=40, dy=40, p=[40, 40, 40, 40])}

def plugin(g, code):
    """Roda codigo na API de plugins, como um plugin instalado, e devolve o JSON que ele imprime."""
    g.wait_for_function("typeof globalThis.ɵloadPlugin === 'function'", timeout=60000)
    with g.expect_console_message(lambda m: m.text.startswith('E2E:'), timeout=30000) as msg:
        g.evaluate("""c => { globalThis.ɵloadPlugin({pluginId: '00000000-0000-0000-0000-000000000000', name: 'e2e', description: '',
          code: c, icon: '', permissions: ['content:read','content:write','library:read','library:write'], allowBackground: true}) }""",
          "(async () => { try { " + code + " console.log('E2E:' + JSON.stringify(typeof res === 'undefined' ? out : res)); } catch (e) { console.log('E2E:' + JSON.stringify({erro: String(e)})); } })()")
    return json.loads(msg.value.text[4:])

def abre(g, fid):
    g.goto('about:blank'); g.goto(f'{B}/#/workspace?team-id={T}&file-id={fid}')
    g.locator('[data-testid="layer-row"]').first.or_(g.get_by_text('Layers', exact=True).first).first.wait_for(timeout=60000); g.wait_for_timeout(2500)

falhas = []
def confere(momento, got):
    if 'erro' in got: raise SystemExit('erro no plugin: ' + got['erro'])
    for n, w in QUER.items():
        dif = {k: (got[n][k], v) for k, v in w.items() if got[n][k] != v}
        print('ok   ' if not dif else 'FALHA', momento, n, '' if not dif else f'(obtido, esperado) {dif}')
        if dif: falhas.append(n)

with sync_playwright() as p:
    b = p.firefox.connect('ws://127.0.0.1:9377/qa-local'); ctx = b.new_context(storage_state=Q + '/../agente/estado.json', viewport={'width': 1600, 'height': 900}); g = ctx.new_page()
    try:
        g.goto(B); R = B + '/api/rpc/command/'
        P = next(x for x in g.request.get(R + f'get-projects?team-id={T}', headers=H).json() if x['name'] == 'QA')['id']
        F = g.request.get(R + f'get-file?id={REF}', headers=H).json()['features']
        nome = 'QA e2e padding %s %s' % (PORTA, time.strftime('%H%M%S'))
        fid = g.request.post(R + 'create-file', headers=H, data=json.dumps({'projectId': P, 'name': nome, 'features': F})).json()['id']
        print(nome, 'em', B); abre(g, fid); e = plugin(g, MONTA)
        if 'erro' in e: raise SystemExit('erro ao montar: ' + e['erro'])
        confere('ao vivo   ', plugin(g, LE)); g.wait_for_timeout(4000)
        abre(g, fid); confere('recarregado', plugin(g, LE)); g.screenshot(path=os.path.dirname(os.path.abspath(__file__)) + f'/padding-{PORTA}.png')
    finally: ctx.close()
if 'control' in falhas: raise SystemExit('INVALIDO: o controle falhou, o teste nao prova nada')
if FALHA: print('OK: o defeito aparece aqui' if falhas else 'ERRO: esperava a falha e ela nao apareceu'); sys.exit(0 if falhas else 1)
print('PASSOU' if not falhas else 'FALHOU'); sys.exit(1 if falhas else 0)
