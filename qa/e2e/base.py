"""Base dos E2E: abre um arquivo novo do projeto QA num contexto proprio do navegador compartilhado.
Monta e le pela API de plugins (com os ajudantes de ../q.js); a acao testada e feita pela interface."""
import os, json, time
from playwright.sync_api import sync_playwright
Q = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
T = '4af8fa17-cddc-8154-8009-2c03e5a2fec0'; REF = '6179c491-770b-80d0-8009-2c3b29283101'
H = {'Accept': 'application/json', 'Content-Type': 'application/json'}
QJS = open(Q + '/q.js').read()

class E2E:
    def __init__(s, porta, nome):
        s.B = f'http://localhost:{porta}'; s.R = s.B + '/api/rpc/command/'; s.pw = sync_playwright().start()
        s.b = s.pw.firefox.connect('ws://127.0.0.1:9377/qa-local')
        s.ctx = s.b.new_context(storage_state=Q + '/../agente/estado.json', viewport={'width': 1600, 'height': 1000}); s.g = s.ctx.new_page(); s.g.set_default_timeout(8000); s.g.set_default_navigation_timeout(60000)
        s.g.goto(s.B, timeout=60000); P = next(x for x in s.get(f'get-projects?team-id={T}') if x['name'] == 'QA')['id']
        s.nome = f'QA {nome} {porta} {time.strftime("%H%M%S")}'
        s.fid = s.g.request.post(s.R + 'create-file', headers=H, data=json.dumps({'projectId': P, 'name': s.nome, 'features': s.get(f'get-file?id={REF}')['features']})).json()['id']
        s.abre()
    def get(s, c): return s.g.request.get(s.R + c, headers=H).json()
    def fecha(s): s.ctx.close(); s.pw.stop()
    def abre(s):
        s.g.goto('about:blank'); s.g.goto(f'{s.B}/#/workspace?team-id={T}&file-id={s.fid}', timeout=60000)
        s.g.get_by_role('tab', name='Layers').wait_for(timeout=60000); s.g.wait_for_function("typeof globalThis.ɵloadPlugin === 'function'", timeout=60000); s.g.wait_for_timeout(1500)
    def js(s, code, ident='S11'):
        """Roda `code` (pode usar q, penpot, return) na API de plugins."""
        code = "(async () => { let r; try { " + QJS + f"\nq.ID={json.dumps(ident)}; q.nx=penpot.currentPage.root.children.length*400;" + " r = await (async () => {" + code + "\n})(); console.log('E2E:' + JSON.stringify(r ?? null)); } catch (e) { console.log('E2E:' + JSON.stringify({erro: String(e) + ' ' + String(e && e.stack || '').slice(0, 300)})); } })()"
        with s.g.expect_console_message(lambda m: m.text.startswith('E2E:'), timeout=45000) as m:
            s.g.evaluate("c => { globalThis.ɵloadPlugin({pluginId: '00000000-0000-0000-0000-000000000000', name: 'e2e', description: '', code: c, icon: '', permissions: ['content:read','content:write','library:read','library:write'], allowBackground: true}) }", code)
        r = json.loads(m.value.text[4:])
        if isinstance(r, dict) and 'erro' in r: raise RuntimeError(r['erro'])
        return r
    # ---- interface
    def sel(s, *ids): s.js(f"penpot.selection={json.dumps(ids)}.map(i=>q.s(i)); await q.wt(300)"); s.g.wait_for_timeout(400)
    def _token(s, conj, sec, nome):
        g = s.g; g.get_by_role('tab', name='Tokens').first.click(); g.wait_for_timeout(500)
        g.get_by_test_id('tokens-set-item').filter(has_text=conj).first.click(); g.wait_for_timeout(300)
        S = g.get_by_test_id('section-' + sec); p = S.get_by_role('button', name=nome, exact=sec != 'color')
        for _ in range(6):
            if p.count(): break
            f = S.locator('button[aria-expanded="false"]')
            if f.count(): f.first.click()
            g.wait_for_timeout(400)
        return p.first
    def token_clica(s, conj, sec, nome): s._token(conj, sec, nome).click(); s.g.wait_for_timeout(600); s.camadas()
    def token_menu(s, conj, sec, nome, *itens):
        s._token(conj, sec, nome).click(button='right'); s.g.wait_for_timeout(300); M = s.g.get_by_test_id('tokens-context-menu-for-token')
        for i in itens[:-1]: M.get_by_text(i, exact=True).first.hover(); s.g.wait_for_timeout(300)
        M.get_by_text(itens[-1], exact=True).first.click(); s.g.wait_for_timeout(600); s.camadas()
    def token_valor(s, conj, sec, nome, valor):
        s._token(conj, sec, nome).click(button='right'); s.g.get_by_test_id('tokens-context-menu-for-token').get_by_text('Edit token').click()
        M = s.g.get_by_test_id('token-update-create-modal'); M.wait_for(); v = M.get_by_role('combobox', name='Value'); v = v if v.count() else M.get_by_role('textbox', name='Value')
        v.first.fill(valor); s.g.wait_for_timeout(300); M.get_by_label('Name').first.click(); M.get_by_role('button', name='Save').click(); s.g.wait_for_timeout(800); s.camadas()
    def camadas(s): s.g.keyboard.press('Escape'); s.g.get_by_role('tab', name='Layers').first.click()
    @property
    def lado(s): return s.g.get_by_test_id('right-sidebar')
    def foto(s, n): s.g.screenshot(path=f'{Q}/e2e/{n}.png')
