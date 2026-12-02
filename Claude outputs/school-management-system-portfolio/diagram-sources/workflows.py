from common import *
ACT={'Admin':('#0071e3','white'),'Teacher':('#34a853','white'),'Student':('#b45309','white'),'Parent':('#7c3aed','white'),'System':('#6e6e73','white')}
def wf(name,title,nodes,edges,rows=None,min_w=3600):
    d=f'digraph w {{\n{GRAPH}\nrankdir=TB; splines=true; label="{title}"; ranksep=0.9; nodesep=0.5;\nnode [fillcolor="white", margin="0.2,0.12"];\n'
    for k,(actor,head,sub) in nodes.items():
        c=ACT[actor][0]
        subs=''.join(f'<TR><TD ALIGN="LEFT"><FONT COLOR="{MUTE}" POINT-SIZE="11">{x}</FONT></TD></TR>' for x in sub)
        d+=f'{k} [label=<<TABLE BORDER="0" CELLSPACING="0" CELLPADDING="1"><TR><TD ALIGN="LEFT"><FONT COLOR="{c}" POINT-SIZE="10"><B>{actor.upper()}</B></FONT></TD></TR><TR><TD ALIGN="LEFT"><B>{head}</B></TD></TR>{subs}</TABLE>>, color="{c}", penwidth=1.4];\n'
    for e in edges:
        a,b=e[0],e[1]; l=e[2] if len(e)>2 else ''
        sty=' style=dashed' if l.startswith('~') else ''
        d+=f'{a} -> {b} [label="{l.lstrip("~")}"{sty}];\n'
    for r in (rows or []):
        d+='{rank=same; '+'; '.join(r)+'}\n'
    leg=''.join(f'<TR><TD BGCOLOR="{c}" WIDTH="12" HEIGHT="12"></TD><TD ALIGN="LEFT"> {a}</TD></TR>' for a,(c,_) in ACT.items() if any(n[0]==a for n in nodes.values()))
    d+=f'legend [shape=plain, style="", label=<<TABLE BORDER="0" CELLSPACING="4">{leg}</TABLE>>]; legend -> a [style=invis];\n}}\n'
    svg=render(name,d); print(name,to_webp(svg,name,min_w=min_w))
wf('sms-workflow-admission','Admission and enrollment',{
 'a':('Admin','Record application',['POST /api/admissions','status SUBMITTED']),
 'b':('Admin','Review',['UNDER_REVIEW']),
 'c':('Admin','Decide',['ACCEPTED, or REJECTED / WITHDRAWN','rejection and withdrawal stop here']),
 'd':('Admin','Enroll applicant',['creates the student record','status ENROLLED, one time only']),
 'e':('Admin','Place in a classroom',['capacity checked','history kept per classroom']),
 'f':('Admin','Provision accounts',['student and parent logins','parent linked to child']),
 'g':('Student','Enroll in subjects',['admin, or self-service in an open registration window','no duplicate subject per term']),
 'h':('System','Timetable and dashboard',['lessons in force today','subject snapshot kept for transcripts'])},
 [('a','b'),('b','c'),('c','d','accepted'),('d','e'),('e','f'),('f','g'),('g','h')],rows=[['a','b','c','d'],['e','f','g','h']])
wf('sms-workflow-attendance','Attendance and absence excuse',{
 'a':('Teacher','Take attendance',['single or bulk','only for their own subjects, never future dates','PRESENT · ABSENT · LATE']),
 'b':('System','Record kept',['every change stored in attendance history','alert rules flag repeated absence']),
 'c':('Parent','Submit absence excuse',['linked child only','PENDING']),
 'd':('Teacher','Homeroom teacher or admin decides',['approve: ABSENT becomes EXCUSED','reject: a note is required']),
 'e':('Parent','Notified of the decision',['rejection reason included']),
 'f':('Student','Request a correction',['student or parent, for a wrong mark']),
 'g':('Teacher','Approve or reject correction',['approved change written to history'])},
 [('a','b'),('b','c','~absent day'),('c','d'),('d','e'),('b','f','~wrong mark'),('f','g'),('g','b','~updates')],rows=[['a','b','c','d','e'],['f','g']])
wf('sms-workflow-grading','Assignment and official grading',{
 'a':('Teacher','Create and publish assignment',['DRAFT → PUBLISHED']),
 'b':('Student','Submit work',['files and text, late flagged','new attempt after RETURNED']),
 'c':('Teacher','Review',['score and feedback','GRADED, or RETURNED for another try']),
 'd':('Teacher','Send marks to gradebook',['draft grades only, safe to repeat','conflicts reported, not overwritten']),
 'e':('Teacher','Submit grades',['DRAFT → SUBMITTED']),
 'f':('Admin','Publish',['SUBMITTED → PUBLISHED','student notified; scale gives letter and points']),
 'g':('Admin','Lock',['LOCKED at term end','unlock reopens']),
 'h':('Student','Appeal a grade',['own published grade only','one pending appeal per grade']),
 'i':('Teacher','Decide appeal',['note required','a decision never changes the grade']),
 'j':('Admin','Correct through the workflow',['return or unlock, correct, resubmit, publish','change recorded in grade history'])},
 [('a','b'),('b','c'),('c','b','~returned'),('c','d'),('d','e'),('e','f'),('f','g'),('f','h'),('h','i'),('i','j','accepted'),('j','e','~corrected grade'),('f','e','~returned to draft')],rows=[['a','b','c','d','e'],['f','g','h','i','j']],min_w=3600)
wf('sms-workflow-finance','Finance and payment',{
 'a':('System','Create invoices',['nightly job from fee structures','or Admin creates one by hand']),
 'b':('Admin','Adjust the amount',['scholarships and discounts','adjustments, never silent edits']),
 'c':('Admin','Installment plan',['parts must add up to the total','dates increase; replaced plans kept']),
 'd':('Admin','Record payment',['cash, bank transfer or card','receipt number, idempotency key']),
 'e':('System','Status follows balance',['UNPAID → PARTIALLY_PAID → PAID','nightly job sets OVERDUE']),
 'f':('Admin','Correct a mistake',['reversal entry, original kept','cancel only if nothing paid']),
 'g':('Student','View invoices and receipts',['own records only','PDF receipt and statement']),
 'h':('Parent','View child finances',['linked children only','reminders before due dates'])},
 [('a','b'),('b','c'),('c','d'),('d','e'),('d','f','~mistake'),('f','e'),('e','g'),('e','h')],rows=[['a','b','c','d'],['f','e','g','h']])
