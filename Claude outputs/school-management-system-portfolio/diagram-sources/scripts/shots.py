from h import *
import re,textwrap
from PIL import Image,ImageDraw,ImageFont
O='/work/portfolio/screenshots'
MONO='/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf'; MONOB='/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf'
UI='/usr/share/fonts/opentype/inter/Inter-Regular.otf'; UIB='/usr/share/fonts/opentype/inter/Inter-SemiBold.otf'
SECRET=re.compile(r'(token|password|secret|authorization)',re.I)
def mask(o):
    if isinstance(o,dict): return {k:('••••••••' if SECRET.search(k) and isinstance(v,str) else mask(v)) for k,v in o.items()}
    if isinstance(o,list): return [mask(x) for x in o]
    return o
def trim(o,n=3,d=0):
    if isinstance(o,list): return [trim(x,n,d+1) for x in o[:n]]+(['… %d more'%(len(o)-n)] if len(o)>n else [])
    if isinstance(o,dict): return {k:trim(v,n,d+1) for k,v in o.items()}
    return o
def render(path,title,role,method,url,status,body,maxlines=34,note=None):
    txt=json.dumps(mask(trim(body)),indent=2,ensure_ascii=False)
    lines=[]
    for l in txt.split('\n'): lines+=textwrap.wrap(l,92,subsequent_indent='    ',drop_whitespace=False) or ['']
    if len(lines)>maxlines: lines=lines[:maxlines]+['  … (truncated for display)']
    W=1600; fm=ImageFont.truetype(MONO,22); fb=ImageFont.truetype(MONOB,22); fu=ImageFont.truetype(UIB,26); fs=ImageFont.truetype(UI,20)
    lh=31; H=210+lh*len(lines)+60
    im=Image.new('RGB',(W,H),'#f5f5f7'); d=ImageDraw.Draw(im)
    d.rounded_rectangle((40,30,W-40,H-30),18,fill='#1d1d1f'); d.rounded_rectangle((40,30,W-40,92),18,fill='#2c2c2e'); d.rectangle((40,70,W-40,92),fill='#2c2c2e')
    for i,c in enumerate(('#ff5f57','#febc2e','#28c840')): d.ellipse((66+i*30,52,84+i*30,70),fill=c)
    d.text((W//2,61),title,font=fu,fill='#f5f5f7',anchor='mm')
    d.text((74,114),f'{role}',font=fs,fill='#98989d'); 
    col='#30d158' if status<300 else '#ff9f0a' if status<500 else '#ff453a'
    d.text((74,150),method,font=fb,fill='#0a84ff'); d.text((74+fb.getlength(method+' '),150),url,font=fm,fill='#f5f5f7')
    d.text((W-74,150),f'HTTP {status}',font=fb,fill=col,anchor='ra')
    d.line((74,192,W-74,192),fill='#3a3a3c')
    y=210
    for l in lines:
        c='#f5f5f7'
        m=re.match(r'(\s*)("[^"]+")(: )(.*)',l)
        if m:
            x=74; 
            for part,colr in ((m.group(1),c),(m.group(2),'#64d2ff'),(m.group(3),'#98989d')):
                d.text((x,y),part,font=fm,fill=colr); x+=fm.getlength(part)
            v=m.group(4); vc='#ffd60a' if v[:1].isdigit() or v[:1]=='-' else '#ff9f0a' if v.startswith('"') else '#bf5af2'
            d.text((x,y),v,font=fm,fill=vc)
        else: d.text((74,y),l,font=fm,fill=c)
        y+=lh
    if note: d.text((W-74,H-62),note,font=fs,fill='#98989d',anchor='ra')
    im.save(path,'WEBP',quality=92,method=6); print(path,im.size)
t=tokens();A,T,S,P=t['A'],t['T'],t['S'],t['P']
def shot(f,title,role,tok,p,m='GET',body=None,pick=None,**k):
    s,j=call(tok,m,p,body)
    if pick: j=pick(j)
    print('  status',s); render(f'{O}/{f}',title,role,m,p,s,j,**k)
# discover ids
s,gl=call(A,'GET','/api/grades?studentId=16&size=100&page=2'); 
gid=[g['id'] for g in gl['data'] if g['examType']=='ASSIGNMENT'][0]
s,il=call(A,'GET','/api/invoices?size=100'); iid=[i['id'] for i in il['data'] if i['description']=='Demo lab fee'][0]
s,pl=call(A,'GET',f'/api/invoices/{iid}/payments'); 
shot('admin/sms-admin-01-dashboard.webp','Administrator · dashboard','ADMIN',A,'/api/dashboard',pick=lambda j:{k:j[k] for k in ('role','waiting','outstandingBalance')})
shot('admin/sms-admin-02-admission-enrollment.webp','Administrator · admissions pipeline','ADMIN',A,'/api/admissions?size=2')
shot('admin/sms-admin-03-grade-approval.webp','Administrator · grade audit trail','ADMIN',A,f'/api/grades/{gid}/history')
shot('admin/sms-admin-04-invoices-payments.webp','Administrator · invoice, scholarship and reversal','ADMIN',A,f'/api/invoices/{iid}')
shot('teacher/sms-teacher-01-schedule.webp','Teacher · today’s lessons','TEACHER',T,'/api/dashboard',pick=lambda j:{'role':j['role'],'waiting':j['waiting'],'todayLessons':[{k:l[k] for k in ('date','startTime','endTime','title','classRoom','status')} for l in j['todayLessons']]})
shot('teacher/sms-teacher-02-attendance.webp','Teacher · attendance records','TEACHER',T,'/api/attendances?studentId=16&size=3')
shot('teacher/sms-teacher-03-submissions.webp','Teacher · submissions and gradebook','TEACHER',T,'/api/assignments/1/submissions')
shot('student/sms-student-01-progress.webp','Student · own profile and progress','STUDENT',S,'/api/students/me',pick=lambda j:{k:j[k] for k in ('attendanceRate','profile','recentGrades') if k in j})
shot('student/sms-student-02-submission.webp','Student · own submission and feedback','STUDENT',S,'/api/assignments/1/submissions/mine')
shot('student/sms-student-03-report-card.webp','Student · report card','STUDENT',S,'/api/students/me/report-card?termId=1')
shot('parent/sms-parent-01-child-dashboard.webp','Parent · family dashboard','PARENT',P,'/api/dashboard',pick=lambda j:{'role':j['role'],'waiting':j['waiting'],'outstandingBalance':j['outstandingBalance']})
shot('parent/sms-parent-02-attendance.webp','Parent · child attendance summary','PARENT',P,'/api/students/16/attendance/summary')
shot('parent/sms-parent-03-finance.webp','Parent · child invoices','PARENT',P,'/api/invoices?studentId=16')
# api-02: login then authenticated call
s,j=call(None,'POST','/api/auth/login',{'email':'dara.student@demo.invalid','password':'(demo password)'.replace('(demo password)',DPW)})
render(f'{O}/api/sms-api-02-authenticated-request.webp','API · sign in, then an authenticated request','STUDENT','POST','/api/auth/login',s,{'request':{'email':'dara.student@demo.invalid','password':'••••••••'},'response':{k:(v if k in('tokenType','expiresIn') else '••••••••') for k,v in j.items()}},note='Authorization: Bearer ••••••••  →  GET /api/students/me  → %d'%call(j['accessToken'],'GET','/api/students/me')[0])
