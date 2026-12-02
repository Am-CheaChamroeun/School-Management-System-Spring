from common import *
from xml.sax.saxutils import escape as x
P=['Client','Security filters','Auth service','Redis','PostgreSQL','Business service']
W=250; X0=170; Y0=150; STEP=62
xs={p:X0+i*W for i,p in enumerate(P)}
M=[ # (from,to,text,kind) kind: msg, ret, note(section)
('sec','1 · Sign in'),
('Client','Security filters','POST /api/auth/login  {email, password}','msg'),
('Security filters','Auth service','public route: no token needed','msg'),
('Auth service','Redis','sign-in throttle check (429 after repeated failures)','msg'),
('Auth service','PostgreSQL','load account, check hashed password, enabled and not suspended','msg'),
('Auth service','Redis','store refresh token as a hash (works once, 7 days)','msg'),
('Client','Auth service','access token (15 min) + refresh token','ret'),
('sec','2 · Call a protected endpoint'),
('Client','Security filters','request with  Authorization: Bearer <access token>','msg'),
('Security filters','Redis','is this session revoked?','msg'),
('Security filters','PostgreSQL','token version still matches the account?','msg'),
('Security filters','Business service','signed-in user and role','msg'),
('Business service','Business service','@PreAuthorize role check, then record-level ownership check','self'),
('Business service','PostgreSQL','read or write in one transaction','msg'),
('Client','Business service','JSON response, or 401 / 403 / 404 / 409 via one handler','ret'),
('sec','3 · Refresh, sign out and administrator reset'),
('Client','Auth service','POST /api/auth/refresh: old refresh token is used up, a new pair is issued','msg'),
('Client','Auth service','POST /api/auth/logout: the session is ended','msg'),
('Auth service','Redis','Admin reset: void password, raise token version, revoke refresh tokens','msg'),
('Client','Auth service','reset link by email (15 min); old tokens stop working at once','ret'),
]
H=Y0+len(M)*STEP+60; Wd=X0+W*(len(P)-1)+170
o=[f'<svg xmlns="http://www.w3.org/2000/svg" width="{Wd}" height="{H}" viewBox="0 0 {Wd} {H}" font-family="Inter">',
f'<rect width="100%" height="100%" fill="#fff"/>',
f'<text x="{Wd/2}" y="64" text-anchor="middle" font-size="30" fill="{INK}">Authentication and authorization</text>',
'<defs><marker id="a" markerWidth="9" markerHeight="9" refX="8" refY="4.5" orient="auto"><path d="M0,0 L9,4.5 L0,9 z" fill="#6e6e73"/></marker><marker id="b" markerWidth="9" markerHeight="9" refX="8" refY="4.5" orient="auto"><path d="M0,0 L9,4.5 L0,9 z" fill="#0071e3"/></marker></defs>']
for p in P:
    o.append(f'<rect x="{xs[p]-80}" y="100" width="160" height="42" rx="12" fill="{PANEL}" stroke="{LINE}"/><text x="{xs[p]}" y="127" text-anchor="middle" font-size="15" font-weight="600" fill="{INK}">{p}</text>')
    o.append(f'<line x1="{xs[p]}" y1="142" x2="{xs[p]}" y2="{H-30}" stroke="{LINE}" stroke-dasharray="4 5"/>')
y=Y0+20
for m in M:
    if m[0]=='sec':
        o.append(f'<rect x="40" y="{y-22}" width="{Wd-80}" height="34" rx="8" fill="{PANEL}"/><text x="58" y="{y}" font-size="15" font-weight="600" fill="{BLUE}">{x(m[1])}</text>'); y+=STEP-8; continue
    a,b,t,k=m
    if k=='self':
        o.append(f'<path d="M{xs[a]},{y} h46 v26 h-46" fill="none" stroke="#6e6e73" stroke-width="1.4" marker-end="url(#a)"/><text x="{xs[a]-12}" y="{y+8}" text-anchor="end" font-size="13" fill="{INK}">{x(t)}</text>')
    else:
        x1,x2=xs[a],xs[b]
        if k=='ret': x1,x2=x2,x1
        col='#0071e3' if k=='ret' else '#6e6e73'; mk='b' if k=='ret' else 'a'
        dash=' stroke-dasharray="6 5"' if k=='ret' else ''
        o.append(f'<line x1="{x1}" y1="{y}" x2="{x2+(-8 if x2>x1 else 8)}" y2="{y}" stroke="{col}" stroke-width="1.6"{dash} marker-end="url(#{mk})"/>')
        tx=(xs[a]+xs[b])/2; o.append(f'<text x="{tx}" y="{y-9}" text-anchor="middle" font-size="13" fill="{INK}">{x(t)}</text>')
    y+=STEP
o.append('</svg>')
open('sms-authentication.svg','w').write('\n'.join(o))
print(to_webp('sms-authentication.svg','sms-authentication',min_w=3600))
