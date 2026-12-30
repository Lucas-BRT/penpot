"""Monta a imagem local do backend: a oficial + os fontes corrigidos de common/src do ramo local (o jar oficial leva fontes, nao classes).
uso: python3 -I montar.py VERSAO IMAGEM   (compara com a tag VERSAO de ~/Projects/penpot)"""
import os, shutil, subprocess, sys, zipfile
ver, img = sys.argv[1:3]; here = os.path.dirname(os.path.abspath(__file__)); repo = os.path.expanduser('~/Projects/penpot'); base = 'penpotapp/backend:' + ver
git = lambda *a: subprocess.run(['git', '-C', repo, *a], check=True, capture_output=True).stdout
mud = git('diff', '--name-only', ver, 'HEAD', '--', 'common/src', 'backend/src', 'backend/resources').decode().split()
assert mud and all(m.startswith('common/src/') for m in mud), mud
cid = subprocess.run(['docker', 'create', base], check=True, capture_output=True, text=True).stdout.strip()
try: subprocess.run(['docker', 'cp', cid + ':/opt/penpot/backend/penpot.jar', here + '/oficial.jar'], check=True)
finally: subprocess.run(['docker', 'rm', cid], check=True, capture_output=True)
novo = {m[len('common/src/'):]: git('show', 'HEAD:' + m) for m in mud}; visto = set()
with zipfile.ZipFile(here + '/oficial.jar') as a, zipfile.ZipFile(here + '/penpot.jar', 'w', zipfile.ZIP_DEFLATED) as b:
    mods = tuple(k.rsplit('.', 1)[0] for k in novo)  # classe compilada de um modulo alterado teria prioridade sobre o fonte
    assert not [n for n in a.namelist() if n.endswith('.class') and n.startswith(mods)], 'modulo alterado compilado no jar'
    for i in a.infolist():
        d = a.read(i)
        if i.filename in novo:
            assert d == git('show', ver + ':common/src/' + i.filename), i.filename + ' do jar difere da tag'
            d = novo[i.filename]; visto.add(i.filename)
        b.writestr(i, d)
assert visto == set(novo), set(novo) - visto
os.remove(here + '/oficial.jar')
open(here + '/Dockerfile', 'w').write('ARG BASE\nFROM ${BASE}\nCOPY --chown=penpot:penpot penpot.jar /opt/penpot/backend/penpot.jar\n')
subprocess.run(['docker', 'build', '-q', '--build-arg', 'BASE=' + base, '-t', img, here], check=True); os.remove(here + '/penpot.jar')
print('ok', img, sorted(visto))
