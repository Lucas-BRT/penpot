"""Monta a imagem local do frontend: a oficial + o JS compilado de ~/Projects/penpot.
uso: python3 -I montar.py VERSAO TAG_COMPILADA IMAGEM
TAG_COMPILADA e o VERSION_TAG usado no `shadow-cljs release` (ex.: 2.20.2-1798578000)."""
import base64, hashlib, io, os, re, shutil, subprocess, sys, tarfile
ver, tag, img = sys.argv[1:4]
here = os.path.dirname(os.path.abspath(__file__)); base = 'penpotapp/frontend:' + ver
js = os.path.expanduser('~/Projects/penpot/frontend/resources/public/js/')
MOD = ['libs', 'main', 'main-auth', 'main-dashboard', 'main-settings', 'main-viewer', 'main-workspace',
       'rasterizer', 'render', 'shared', 'util-highlight', 'worker/main']
HTML = ['index.html', 'challenge.html', 'render.html', 'rasterizer.html']
raw = subprocess.run(['docker', 'run', '--rm', '--entrypoint', 'tar', base, 'cf', '-', '-C', '/var/www/app', *HTML,
                      'js/render-wasm.js', '-C', '/etc/nginx', 'csp-script-hashes.txt'], check=True, capture_output=True).stdout
t = tarfile.open(fileobj=io.BytesIO(raw)); of = {m.name: t.extractfile(m).read().decode() for m in t.getmembers()}
old = re.search(r'penpotVersionTag = "([^"]+)"', of['index.html'])[1]
def hashes(pages):
    out = {}
    for h in pages:
        for attrs, body in re.findall(r'<script\b([^>]*)>([\s\S]*?)</script>', h):
            if 'src=' not in attrs: out["'sha256-%s'" % base64.b64encode(hashlib.sha256(body.encode()).digest()).decode()] = 1
    return list(out)
assert set(hashes(of[h] for h in HTML)) == set(of['csp-script-hashes.txt'].split()), 'nao reproduzi os hashes oficiais'
app = here + '/app'; shutil.rmtree(app, ignore_errors=True); os.makedirs(app + '/js/worker')
def put(p, s): open(app + '/' + p, 'w').write(s)
new = {h: of[h].replace(old, tag) for h in HTML}
for h in HTML: put(h, new[h])
put('js/render-wasm.js', of['js/render-wasm.js'].replace(old, tag))
for m in MOD:
    s = open(js + m + '.js').read()
    if m == 'worker/main': s = s.replace('./render.js', './render.js?version=' + tag)
    if m == 'shared': assert tag in s, 'JS compilado com outro VERSION_TAG'
    put('js/' + m + '.js', s)
open(here + '/csp-script-hashes.txt', 'w').write(' '.join(hashes(new.values())) + '\n')
subprocess.run(['docker', 'build', '-q', '--build-arg', 'BASE=' + base, '-t', img, here], check=True)
print('ok', img, old, '->', tag)
