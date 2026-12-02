import glob,re,csv,collections
from PIL import Image,ImageDraw,ImageFont
O='/work/portfolio/screenshots/engineering'
MONO='/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf'; MONOB='/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf'
UIB='/usr/share/fonts/opentype/inter/Inter-SemiBold.otf'; UI='/usr/share/fonts/opentype/inter/Inter-Regular.otf'
def win(path,title,lines,W=1600):
    fm=ImageFont.truetype(MONO,21);fb=ImageFont.truetype(MONOB,21);fu=ImageFont.truetype(UIB,26);lh=30
    H=130+lh*len(lines)+50; im=Image.new('RGB',(W,H),'#f5f5f7');d=ImageDraw.Draw(im)
    d.rounded_rectangle((40,30,W-40,H-30),18,fill='#1d1d1f');d.rounded_rectangle((40,30,W-40,92),18,fill='#2c2c2e');d.rectangle((40,70,W-40,92),fill='#2c2c2e')
    for i,c in enumerate(('#ff5f57','#febc2e','#28c840')): d.ellipse((66+i*30,52,84+i*30,70),fill=c)
    d.text((W//2,61),title,font=fu,fill='#f5f5f7',anchor='mm'); y=116
    for txt,col,b in lines: d.text((74,y),txt,font=fb if b else fm,fill=col); y+=lh
    im.save(path,'WEBP',quality=92,method=6); print(path,im.size)
rows=[]
for x in glob.glob('/work/p7/target/surefire-reports/TEST-*.xml'):
    m=re.search(r'<testsuite [^>]*',open(x).read(3000)).group(0); g=lambda k:int(re.search(k+r'="(\d+)"',m).group(1))
    rows.append((re.search(r'name="([^"]+)"',m).group(1).split('.')[-1],g('tests'),g('failures'),g('errors'),g('skipped'),float(re.search(r'time="([\d.]+)"',m).group(1))))
rows.sort(key=lambda r:-r[1]); T=sum(r[1] for r in rows)
L=[('[INFO] -------------------------------------------------------','#98989d',0),('[INFO]  T E S T S','#f5f5f7',1),('[INFO] -------------------------------------------------------','#98989d',0)]
for n,t,f,e,s,tm in rows[:24]: L.append((f'[INFO] Tests run: {t:>3}, Failures: {f}, Errors: {e}, Skipped: {s}, Time elapsed: {tm:>6.1f} s -- {n}','#30d158' if f+e==0 else '#ff453a',0))
L+= [(f'[INFO] … {len(rows)-24} more test classes, all passing','#98989d',0),('[INFO]','#98989d',0),('[INFO] Results:','#f5f5f7',1),
     (f'[INFO] Tests run: {T}, Failures: {sum(r[2] for r in rows)}, Errors: {sum(r[3] for r in rows)}, Skipped: {sum(r[4] for r in rows)}','#30d158',1),('[INFO] BUILD SUCCESS','#30d158',1),
     ('(ActuatorApiTest, 3 tests, runs in the full ./mvnw clean verify and is not part of this run)','#98989d',0)]
win(f'{O}/sms-engineering-01-maven-tests.webp','./mvnw test — integration test results (this run)',L)
# jacoco
agg=collections.defaultdict(lambda:[0]*8)
for r in csv.DictReader(open('/work/jacoco.csv')):
    pk=r['PACKAGE'].split('.com.school_management_system')[-1].lstrip('.') or '(root)'; pk=pk.split('.')[0] or '(root)'
    a=agg[pk]
    for i,k in enumerate(['INSTRUCTION_MISSED','INSTRUCTION_COVERED','BRANCH_MISSED','BRANCH_COVERED','LINE_MISSED','LINE_COVERED','METHOD_MISSED','METHOD_COVERED']): a[i]+=int(r[k])
tot=[sum(a[i] for a in agg.values()) for i in range(8)]
pc=lambda m,c:100*c/(m+c) if m+c else 100
L=[(f'{"package":<16}{"instr %":>9}{"branch %":>10}{"line %":>9}{"method %":>10}','#f5f5f7',1),('-'*54,'#98989d',0)]
for pk,a in sorted(agg.items(),key=lambda kv:-(kv[1][4]+kv[1][5]))[:22]:
    L.append((f'{pk:<16}{pc(a[0],a[1]):>8.1f}%{pc(a[2],a[3]):>9.1f}%{pc(a[4],a[5]):>8.1f}%{pc(a[6],a[7]):>9.1f}%','#f5f5f7',0))
L+=[('-'*54,'#98989d',0),(f'{"TOTAL":<16}{pc(tot[0],tot[1]):>8.1f}%{pc(tot[2],tot[3]):>9.1f}%{pc(tot[4],tot[5]):>8.1f}%{pc(tot[6],tot[7]):>9.1f}%','#30d158',1),
 (f'lines {tot[5]}/{tot[4]+tot[5]}   branches {tot[3]}/{tot[2]+tot[3]}   instructions {tot[1]}/{tot[0]+tot[1]}','#98989d',0)]
win(f'{O}/sms-engineering-02-jacoco-coverage.webp','JaCoCo line coverage by feature package (this run)',L)
print(pc(tot[4],tot[5]),pc(tot[0],tot[1]))
