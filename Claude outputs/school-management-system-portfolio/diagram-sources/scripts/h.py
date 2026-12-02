import json,urllib.request,urllib.error,datetime as dt,os
B='http://localhost:8080'
op=urllib.request.build_opener(urllib.request.ProxyHandler({}))
LOG=[]
def call(tok,m,p,body=None,raw=False,hdr=None):
    r=urllib.request.Request(B+p,method=m,data=None if body is None else json.dumps(body).encode(),headers={'Accept':'application/json',**({'Content-Type':'application/json'} if body is not None else {}),**({'Authorization':'Bearer '+tok} if tok else {}),**(hdr or {})})
    try:
        with op.open(r,timeout=60) as x: t=x.read(); s=x.status; ct=x.headers.get('content-type','')
    except urllib.error.HTTPError as e: t=e.read(); s=e.code; ct=e.headers.get('content-type','')
    LOG.append((m,p,s))
    if raw: return s,t
    try: j=json.loads(t) if t and 'json' in ct else None
    except Exception: j=None
    return s,j
def login(e,p):
    s,j=call(None,'POST','/api/auth/login',{'email':e,'password':p}); assert s==200,(e,s,j); return j['accessToken'],j.get('refreshToken')
ADMIN_PW=open('/tmp/demo/pw').read().strip(); DPW=open('/tmp/demo/dpw').read().strip()
def tokens():
    A,_=login('admin@demo.invalid',ADMIN_PW)
    return dict(A=A,T=login('sophea.teacher@demo.invalid',DPW)[0],S=login('dara.student@demo.invalid',DPW)[0],P=login('sokha.parent@demo.invalid',DPW)[0])
