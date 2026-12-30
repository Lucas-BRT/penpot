"""comparar_projeto.py coleta PORTA | compara : le o arquivo do usuario (sem editar) em cada versao e compara dados, validate() e imagem de cada quadro.
uv run -q --no-project --with playwright --with pillow python -I -u comparar_projeto.py ..."""
import sys, os, json, base64, time; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import *
F = os.environ['ARQUIVO']; D = os.path.expanduser('~/Projects/penpot-local/qa/projeto-cmp')
class Ler(E2E):
    def __init__(s, porta):
        s.B = f'http://localhost:{porta}'; s.R = s.B + '/api/rpc/command/'; s.pw = sync_playwright().start(); s.b = s.pw.firefox.connect('ws://127.0.0.1:9377/qa-local')
        s.ctx = s.b.new_context(storage_state=Q + '/../agente/estado.json', viewport={'width': 1600, 'height': 1000}); s.g = s.ctx.new_page(); s.g.set_default_timeout(60000); s.g.goto(s.B); s.fid = F; s.abre()
DUMP = r"""const J=x=>JSON.parse(JSON.stringify(x??null)), n=v=>typeof v==='number'?Math.round(v*100)/100:v, o=[];
const w=(s,t)=>{ const f=s.flex; o.push([s.id,t+'/'+s.name,{x:n(s.x),y:n(s.y),w:n(s.width),h:n(s.height),op:s.opacity,vis:s.visible,fills:s.fills==='mixed'?'mixed':J(s.fills),strokes:J(s.strokes),tok:J(s.tokens),r:n(s.borderRadius),txt:s.type==='text'?[s.characters,s.fontSize,s.fontFamily,s.fontWeight,s.lineHeight]:null,
 flex:f?[f.dir,f.alignItems,f.justifyContent,n(f.columnGap),n(f.rowGap),n(f.topPadding),n(f.rightPadding),n(f.bottomPadding),n(f.leftPadding),f.horizontalSizing,f.verticalSizing]:null,copia:s.isComponentCopyInstance?.()||false}]); (s.children||[]).forEach(c=>w(c,t+'/'+s.name))};
penpot.currentPage.root.children.forEach(s=>w(s,'')); return o"""
def coleta(porta):
    os.makedirs(f'{D}/{porta}', exist_ok=True); e = Ler(porta); g = e.g; g.wait_for_timeout(5000); R = {}
    P = e.js("return penpot.currentFile.pages.map(p=>[p.id,p.name])")
    for pid, pn in P:
        e.js(f"await penpot.openPage(penpot.currentFile.pages.find(p=>p.id==={json.dumps(pid)}),false); await q.wt(4000)"); d = e.js(DUMP); raiz = e.js("return penpot.currentPage.root.children.map(s=>[s.id,s.name,s.width,s.height])")
        R[pn] = d; print(porta, pn, len(d), 'camadas', len(raiz), 'quadros', flush=True)
        for k, (i, nome, w, h) in enumerate(raiz):
            if w * h > 12e6 or w < 1 or h < 1: print('  sem imagem', nome, w, h); continue
            for v in range(2 if k == 0 else 1):  # a primeira exportacao apos abrir pode sair sem as fontes
                b = e.js(f"const s=penpot.currentPage.getShapeById({json.dumps(i)}); const u=await s.export({{type:'png',scale:1}}); let t=''; for(let j=0;j<u.length;j+=8192) t+=String.fromCharCode(...u.subarray(j,j+8192)); return btoa(t)")
            open(f'{D}/{porta}/{i}.png', 'wb').write(base64.b64decode(b))
    R['_validate'] = e.js("return penpot.currentFile.validate().map(x=>[x.code,x.hint,x.shapeId])"); print(porta, 'validate', R['_validate'], flush=True)
    json.dump(R, open(f'{D}/{porta}.json', 'w')); e.fecha()
def compara():
    from PIL import Image, ImageChops
    a, b = [json.load(open(f'{D}/{p}.json')) for p in ('9001', '9003')]; print('validate', len(a.pop('_validate')), len(b.pop('_validate')))
    for pn in a:
        A = {i: (n, d) for i, n, d in a[pn]}; B = {i: (n, d) for i, n, d in b.get(pn, [])}; dif = []
        for i in A:
            if i not in B: dif.append((A[i][0], 'SUMIU')); continue
            for k, v in A[i][1].items():
                y = B[i][1].get(k)
                if v != y and not (k in 'xywhr' and isinstance(v, (int, float)) and isinstance(y, (int, float)) and abs(v - y) < .11): dif.append((A[i][0], k, v, y))
        dif += [(B[i][0], 'NOVA') for i in B if i not in A]; print(f'== {pn}: {len(A)} camadas, {len(dif)} diferencas'); [print('  ', json.dumps(x, ensure_ascii=False)[:260]) for x in dif[:25]]
    N = {i: pn + n for pn in a for i, n, _ in a[pn]}
    for f in sorted(os.listdir(f'{D}/9001')):
        q = f'{D}/9003/{f}'
        if not os.path.exists(q): print('sem imagem na 9003', N.get(f[:-4])); continue
        x, y = [Image.open(p).convert('RGBA') for p in (f'{D}/9001/{f}', q)]
        if x.size != y.size: print('tamanho', N.get(f[:-4]), x.size, y.size); continue
        m = ImageChops.difference(x, y).convert('RGB'); h = m.convert('L').point(lambda v: 255 if v > 24 else 0); n = h.histogram()[255]
        print(f"{n / (x.size[0] * x.size[1]) * 100:6.2f}% pixels  max {max(c[1] for c in m.getextrema())}  {N.get(f[:-4])}  {h.getbbox()}")
coleta(sys.argv[2]) if sys.argv[1] == 'coleta' else compara()
