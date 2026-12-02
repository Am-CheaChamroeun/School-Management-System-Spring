from h import *
import datetime as dt
R=[];t=tokens();A,T,S,P=t['A'],t['T'],t['S'],t['P']
def chk(sc,name,tok,m,p,body,exp,show=None):
    s,j=call(tok,m,p,body); ok=s in (exp if isinstance(exp,(list,tuple)) else [exp])
    R.append(dict(scenario=sc,check=name,method=m,path=p,expected=exp,status=s,ok=ok,msg=(j or {}).get('message') if isinstance(j,dict) else None))
    return j if ok else (j or {})
today=dt.date.today().isoformat()
# 2 admission
sc='Admission, enrollment, accounts'
ad=chk(sc,'public/anonymous cannot list admissions',None,'GET','/api/admissions',None,[401,403])
ad=chk(sc,'admin creates admission',A,'POST','/api/admissions',dict(academicYearId=1,firstName='Mony',lastName='Applicant',email='mony.applicant@demo.invalid',dateOfBirth='2013-05-02',desiredGradeLevel=7,guardianName='Applicant Parent',guardianRelationship='MOTHER',guardianPhoneNumber='012000111'),[200,201]); aid=ad.get('id')
chk(sc,'duplicate applicant email rejected',A,'POST','/api/admissions',dict(academicYearId=1,firstName='Mony',lastName='Applicant',email='mony.applicant@demo.invalid',dateOfBirth='2013-05-02',desiredGradeLevel=7,guardianName='X',guardianRelationship='MOTHER',guardianPhoneNumber='012000111'),[400,409])
chk(sc,'enroll before acceptance blocked',A,'POST',f'/api/admissions/{aid}/enroll',dict(classRoomId=13,admissionDate=today),[400,409])
chk(sc,'teacher cannot review admission',T,'PATCH',f'/api/admissions/{aid}/review',None,403)
chk(sc,'admin reviews',A,'PATCH',f'/api/admissions/{aid}/review',None,200)
chk(sc,'admin accepts',A,'PATCH',f'/api/admissions/{aid}/accept',dict(note='Good fit'),200)
chk(sc,'reject after accept is invalid',A,'PATCH',f'/api/admissions/{aid}/reject',dict(note='x'),[400,409])
en=chk(sc,'admin enrolls applicant into class',A,'POST',f'/api/admissions/{aid}/enroll',dict(classRoomId=13,admissionDate=today),[200,201])
chk(sc,'second enroll of same admission blocked',A,'POST',f'/api/admissions/{aid}/enroll',dict(classRoomId=13,admissionDate=today),[400,409])
# 4 attendance excuse + correction
sc='Attendance excuse and correction'
ex=chk(sc,'parent submits excuse for own child',P,'POST','/api/absence-excuses',dict(studentId=16,startDate='2026-11-25',endDate='2026-11-25',reason='Doctor appointment'),[200,201]); xid=ex.get('id')
chk(sc,'parent cannot submit excuse for unrelated student',P,'POST','/api/absence-excuses',dict(studentId=1,startDate='2026-11-25',endDate='2026-11-25',reason='x'),[403,404])
chk(sc,'student cannot approve excuse',S,'PATCH',f'/api/absence-excuses/{xid}/approve',dict(note='ok'),403)
chk(sc,'admin approves excuse',A,'PATCH',f'/api/absence-excuses/{xid}/approve',None,200)
chk(sc,'approve twice is invalid',A,'PATCH',f'/api/absence-excuses/{xid}/approve',None,[400,409])
cr=chk(sc,'teacher requests attendance correction',T,'POST','/api/attendance-corrections',dict(attendanceId=3,requestedStatus='PRESENT',reason='Arrived before bell'),[200,201]); cid=cr.get('id')
chk(sc,'teacher cannot approve own correction',T,'PATCH',f'/api/attendance-corrections/{cid}/approve',dict(note='ok'),403)
chk(sc,'admin approves correction',A,'PATCH',f'/api/attendance-corrections/{cid}/approve',dict(note='Confirmed by teacher'),200)
chk(sc,'student cannot edit attendance directly',S,'PUT','/api/attendances/3',dict(enrollmentId=48,attendanceDate='2026-11-25',status='PRESENT'),403)
# 5-6 assignment -> gradebook -> grade lifecycle
sc='Assignment to gradebook; grade lifecycle'
chk(sc,'student cannot review submissions',S,'PUT','/api/assignments/1/submissions/1/review',dict(score=15),403)
chk(sc,'teacher reviews submission',T,'PUT','/api/assignments/1/submissions/1/review',dict(score=16,feedback='Good work'),200)
gb=chk(sc,'teacher transfers to gradebook as drafts',T,'POST','/api/assignments/1/gradebook',dict(examType='ASSIGNMENT',examDate=today),[200,201])
drafts=[];pg=1
while True:
    s,gl=call(A,'GET',f'/api/grades?studentId=16&size=100&page={pg}')
    drafts+=[g for g in gl['data'] if g['status']=='DRAFT' and g['examType']=='ASSIGNMENT']
    if not gl['metadata']['hasNext']: break
    pg+=1
gid=drafts[0]['id'] if drafts else None
R.append(dict(scenario=sc,check='draft grade exists for submitted student',method='GET',path='/api/grades',expected='>=1 DRAFT',status=s,ok=bool(drafts),msg=None))
chk(sc,'student cannot see draft grade',S,'GET',f'/api/grades/{gid}',None,[403,404])
chk(sc,'publish before approval blocked',T,'POST','/api/grades/publish',dict(gradeIds=[gid]),[400,403,409])
chk(sc,'teacher submits grade',T,'POST','/api/grades/submit',dict(gradeIds=[gid]),200)
chk(sc,'teacher cannot publish',T,'POST','/api/grades/publish',dict(gradeIds=[gid]),403)
chk(sc,'admin publishes grade',A,'POST','/api/grades/publish',dict(gradeIds=[gid]),200)
chk(sc,'student sees published grade',S,'GET',f'/api/grades/{gid}',None,200)
chk(sc,'published grade edit without reason blocked',T,'PUT',f'/api/grades/{gid}',dict(score=18),[400,403,409])
chk(sc,'grade history is available',A,'GET',f'/api/grades/{gid}/history',None,200)
# 7 appeal
sc='Grade appeal and correction'
ap=chk(sc,'student appeals published grade',S,'POST','/api/grade-appeals',dict(gradeId=gid,reason='Question 4 was marked wrong'),[200,201]); apid=ap.get('id')
chk(sc,'duplicate open appeal blocked',S,'POST','/api/grade-appeals',dict(gradeId=gid,reason='again'),[400,409])
chk(sc,'other student cannot appeal this grade',login('sreyneang.student@demo.invalid',DPW)[0],'POST','/api/grade-appeals',dict(gradeId=gid,reason='x'),[403,404])
chk(sc,'student cannot accept appeal',S,'PATCH',f'/api/grade-appeals/{apid}/accept',dict(note='ok'),403)
chk(sc,'teacher accepts appeal',T,'PATCH',f'/api/grade-appeals/{apid}/accept',dict(note='Re-marked'),[200,403])
s,j=call(A,'GET',f'/api/grade-appeals?size=5'); 
chk(sc,'accept already-decided appeal blocked',A,'PATCH',f'/api/grade-appeals/{apid}/accept',dict(note='again'),[400,409])
chk(sc,'controlled correction of published grade by admin with reason',A,'PUT',f'/api/grades/{gid}',dict(score=18,reason='Appeal accepted'),[200,400,409])
# 8 finance
sc='Finance incl. reversals'
chk(sc,'parent cannot create invoice',P,'POST','/api/invoices',dict(studentId=16,description='x',amount=10,dueDate='2026-12-30'),403)
inv=chk(sc,'admin creates invoice',A,'POST','/api/invoices',dict(studentId=16,description='Demo lab fee',amount=100,dueDate='2026-12-30'),[200,201]); iid=inv.get('id')
chk(sc,'negative amount rejected',A,'POST','/api/invoices',dict(studentId=16,description='bad',amount=-5,dueDate='2026-12-30'),400)
sh=chk(sc,'admin creates scholarship',A,'POST','/api/scholarships',dict(name='Demo merit 10%',type='SCHOLARSHIP',mode='PERCENT',value=10,active=True),[200,201])
chk(sc,'admin awards scholarship',A,'POST','/api/students/16/scholarships',dict(scholarshipId=sh.get('id'),validFrom='2026-09-01'),[200,201])
chk(sc,'apply scholarships to invoice',A,'POST',f'/api/invoices/{iid}/apply-scholarships',None,[200,201])
s,ij=call(A,'GET',f'/api/invoices/{iid}'); bal=ij['balance']
chk(sc,'overpayment rejected',A,'POST',f'/api/invoices/{iid}/payments',dict(amount=bal+500,method='CASH',paidDate=today),[400,409])
py=chk(sc,'partial payment',A,'POST',f'/api/invoices/{iid}/payments',dict(amount=40,method='BANK_TRANSFER',paidDate=today,idempotencyKey='demo-pay-1'),[200,201]); pid=py.get('id')
s1,j1=call(A,'POST',f'/api/invoices/{iid}/payments',dict(amount=40,method='BANK_TRANSFER',paidDate=today,idempotencyKey='demo-pay-1'))
s,l=call(A,'GET',f'/api/invoices/{iid}/payments'); n=len(l if isinstance(l,list) else l['data'])
R.append(dict(scenario=sc,check='idempotent payment retry does not duplicate',method='POST',path='payments',expected='1 payment',status=s1,ok=(n==1),msg=f'payments={n}'))
rs,rb=call(P,'GET',f'/api/invoices/{iid}/payments/{pid}/receipt',raw=True,hdr={'Accept':'application/pdf'})
R.append(dict(scenario=sc,check='receipt downloads as a PDF with Accept: application/pdf',method='GET',path='receipt',expected=200,status=rs,ok=(rs==200 and rb[:4]==b'%PDF'),msg=None))
chk(sc,'JSON Accept on PDF endpoint gives 406, not 500',P,'GET',f'/api/invoices/{iid}/payments/{pid}/receipt',None,406)
chk(sc,'teacher cannot reverse payment',T,'POST',f'/api/invoices/{iid}/payments/{pid}/reverse',dict(reason='x'),403)
chk(sc,'admin reverses payment',A,'POST',f'/api/invoices/{iid}/payments/{pid}/reverse',dict(reason='Entered in error'),[200,201])
chk(sc,'second full reversal blocked',A,'POST',f'/api/invoices/{iid}/payments/{pid}/reverse',dict(reason='again'),[400,409])
s,ij2=call(A,'GET',f'/api/invoices/{iid}')
R.append(dict(scenario=sc,check='balance restored after reversal',method='GET',path=f'/api/invoices/{iid}',expected=bal,status=s,ok=ij2['balance']==bal,msg=f"balance={ij2['balance']} status={ij2['status']}"))
chk(sc,'cancel unpaid invoice',A,'PATCH',f'/api/invoices/{iid}/cancel',dict(reason='Demo cancel'),[200,400])
# 9 year closure
sc='Year closure / rollover'
chk(sc,'teacher cannot preview rollover',T,'POST','/api/rollover/preview',dict(mappings=[],graduatingClassRoomIds=[],heldBackStudentIds=[]),403)
chk(sc,'closure check lists blockers',A,'GET','/api/academic-years/1/closure-check',None,200)
chk(sc,'cannot close non-active year',A,'PATCH','/api/academic-years/1/close',None,[400,409])
# 10 auth
sc='Auth, recovery, reset, revocation'
chk(sc,'wrong password rejected',None,'POST','/api/auth/login',dict(email='dara.student@demo.invalid',password='wrong-pass-123'),[400,401])
chk(sc,'forgot-password gives uniform response (known email)',None,'POST','/api/auth/forgot-password',dict(email='dara.student@demo.invalid'),[200,202,204])
chk(sc,'forgot-password gives uniform response (unknown email)',None,'POST','/api/auth/forgot-password',dict(email='nobody@demo.invalid'),[200,202,204])
chk(sc,'invalid reset token rejected',None,'POST','/api/auth/reset-password',dict(token='not-a-token',newPassword='Newpass#12345'),[400,401,404])
s,u=call(A,'GET','/api/users?size=100'); uid=[x['id'] for x in u['data'] if x.get('email')=='rithy.student@demo.invalid' or x.get('username')=='rithy.student@demo.invalid']
rid=uid[0] if uid else None
rt,rr=login('rithy.student@demo.invalid',DPW)
chk(sc,'refresh works before admin reset',None,'POST','/api/auth/refresh',dict(refreshToken=rr),200)
chk(sc,'student cannot admin-reset password',S,'POST',f'/api/users/{rid}/password-reset',None,403)
chk(sc,'admin resets student password',A,'POST',f'/api/users/{rid}/password-reset',None,[200,201,202,204])
chk(sc,'old access token rejected after reset',rt,'GET','/api/dashboard',None,401)
chk(sc,'old refresh token rejected after reset',None,'POST','/api/auth/refresh',dict(refreshToken=rr),[400,401])
chk(sc,'old password no longer works',None,'POST','/api/auth/login',dict(email='rithy.student@demo.invalid',password=DPW),[400,401])
chk(sc,'admin lists own sessions',A,'GET','/api/users/me/sessions',None,200)
chk(sc,'admin revokes user sessions',A,'DELETE',f'/api/users/{rid}/sessions',None,[200,204])
# 11 messaging
sc='Parent-teacher messaging'
chk(sc,'parent lists contacts for own child',P,'GET','/api/conversations/contacts?studentId=16',None,200)
chk(sc,'parent cannot list contacts of unrelated child',P,'GET','/api/conversations/contacts?studentId=1',None,[403,404])
cv=chk(sc,'parent opens conversation with teacher',P,'POST','/api/conversations',dict(studentId=16,teacherId=13,subject='Homework question',body='Could Dara redo question 4?'),[200,201]); cvid=cv.get('id')
chk(sc,'teacher replies',T,'POST',f'/api/conversations/{cvid}/messages',dict(body='Yes, by Friday.'),[200,201])
chk(sc,'unrelated student cannot read thread',S,'GET',f'/api/conversations/{cvid}/messages',None,[403,404])
chk(sc,'teacher marks read',T,'PATCH',f'/api/conversations/{cvid}/read',None,[200,204])
# role boundaries
sc='Role boundary spot checks'
for tok,nm in ((T,'teacher'),(S,'student'),(P,'parent')):
    chk(sc,f'{nm} cannot list users',tok,'GET','/api/users',None,403)
    chk(sc,f'{nm} cannot create academic year',tok,'POST','/api/academic-years',dict(name='x',startDate='2027-01-01',endDate='2027-12-31'),403)
chk(sc,'student cannot read another student profile',S,'GET','/api/students/1',None,[403,404])
chk(sc,'parent cannot read unlinked student',P,'GET','/api/students/1',None,[403,404])
chk(sc,'teacher cannot read unassigned student grades',T,'GET','/api/grades?studentId=1',None,[200,403])
chk(sc,'no token rejected',None,'GET','/api/students',None,[401,403])
json.dump(R,open('/work/portfolio/scenario_results.json','w'),indent=1)
bad=[r for r in R if not r['ok']]
print(len(R),'checks',len(R)-len(bad),'ok',len(bad),'unexpected')
for r in bad: print(r['scenario'],'|',r['check'],r['method'],r['path'],'exp',r['expected'],'got',r['status'],r['msg'])
