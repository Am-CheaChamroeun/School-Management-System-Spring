import re,subprocess,os
SRC=os.path.dirname(os.path.abspath(__file__)); OUT=os.path.join(SRC,'..','diagrams')
INK='#1d1d1f'; MUTE='#6e6e73'; LINE='#c7c7cc'; PANEL='#f5f5f7'; BLUE='#0071e3'; WHITE='#ffffff'
FONT='Inter'
def render(name,dot,scale=2.0,width=None):
    d=os.path.join(SRC,name+'.dot'); open(d,'w').write(dot)
    svg=os.path.join(SRC,name+'.svg')
    subprocess.run(['dot','-Tsvg',d,'-o',svg],check=True)
    return svg
def to_webp(svg,name,min_w=2400,max_side=15000,target_w=None):
    from PIL import Image
    Image.MAX_IMAGE_PIXELS=None
    png=os.path.join('/tmp',name+'.png')
    t=open(svg).read(); m=re.search(r'width="(\d+)(pt|)" height="(\d+)(pt|)"',t); f=4/3 if m[2] else 1; w,h=float(m[1])*f,float(m[3])*f
    z=(target_w or max(min_w,w*2))/w
    z=min(z,max_side/max(w,h))
    subprocess.run(['rsvg-convert','-z',f'{z:.4f}',svg,'-o',png],check=True)
    im=Image.open(png).convert('RGB')
    out=os.path.join(OUT,name+'.webp'); im.save(out,'WEBP',quality=90,method=5)
    return im.size
GRAPH=f'''graph [fontname="{FONT}", bgcolor="{WHITE}", pad="0.6", nodesep=0.45, ranksep=0.7, labelloc=t, fontsize=26, fontcolor="{INK}"];
node [fontname="{FONT}", fontsize=13, fontcolor="{INK}", color="{LINE}", style="rounded,filled", fillcolor="{PANEL}", shape=box, margin="0.22,0.14", penwidth=1.2];
edge [fontname="{FONT}", fontsize=11, fontcolor="{MUTE}", color="{MUTE}", arrowsize=0.7, penwidth=1.1];
'''
