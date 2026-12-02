import re
def parse(path):
    s=open(path).read(); tabs={}; refs=[]
    for n,b in re.findall(r'^Table (\w+) \{(.*?)^\}',s,re.M|re.S):
        b=re.sub(r'indexes \{.*?\n  \}','',b,flags=re.S); cols=[]
        for l in b.split('\n'):
            l=l.strip()
            if not l or l.startswith('//'): continue
            m=re.match(r'(\w+) ([\w()\s,]+?)(?: \[(.*)\])?$',l)
            if not m: continue
            name,typ,attr=m.group(1),m.group(2).strip(),m.group(3) or ''
            r=re.search(r'ref: ([<>-]) (\w+)\.(\w+)',attr)
            if r: refs.append((n,name,r.group(2),r.group(3)))
            cols.append((name,typ,'pk' in attr.split(',')[0:2] or attr.startswith('pk'),bool(r),'not null' in attr))
        tabs[n]=cols
    for a,b,c,d in re.findall(r'^Ref: (\w+)\.(\w+) > (\w+)\.(\w+)',s,re.M): refs.append((a,b,c,d))
    return tabs,refs
