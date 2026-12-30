# usage: mcp.py penpot|paper tool 'json-args'
import json,sys,urllib.request,os,re
def url(which):
    if which=='paper': return 'http://127.0.0.1:29979/mcp'
    c=json.load(open(os.path.join(os.environ.get('CLAUDE_CONFIG_DIR',os.path.expanduser('~')),'.claude.json')))
    return c['mcpServers']['penpot-local']['url']
class M:
    def __init__(s,which): 
        s.u=url(which); s.sid=None
        s.rpc('initialize',{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"cli","version":"1"}},1)
        s.rpc('notifications/initialized',None,None)
    def rpc(s,m,p,i):
        h={'Content-Type':'application/json','Accept':'application/json, text/event-stream'}
        if s.sid: h['Mcp-Session-Id']=s.sid
        b={"jsonrpc":"2.0","method":m}
        if p is not None: b['params']=p
        if i: b['id']=i
        r=urllib.request.urlopen(urllib.request.Request(s.u,json.dumps(b).encode(),h),timeout=120)
        s.sid=r.headers.get('mcp-session-id') or s.sid
        if not i: return
        t=r.read().decode() if 'json' in r.headers.get('content-type','') else None
        if t is None:
            for line in r:
                line=line.decode()
                if line.startswith('data:'): 
                    t=line[5:].strip()
                    if '"id"' in t: break
        return json.JSONDecoder().raw_decode(t.lstrip())[0]
    def call(s,tool,args): return s.rpc('tools/call',{"name":tool,"arguments":args},9)
if __name__=='__main__':
    r=M(sys.argv[1]).call(sys.argv[2],json.loads(sys.argv[3]))
    for c in r.get('result',{}).get('content',[r]): print((c.get('text') or json.dumps(c)[:300])[:6000] if isinstance(c,dict) else c)
