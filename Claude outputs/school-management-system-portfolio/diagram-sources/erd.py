from common import *; import dbml
tabs,refs=dbml.parse('/work/p7/schema.dbml')
G={
'Identity and system':['users','audit_log','notification_preferences','in_app_notifications','email_outbox','school_settings','data_migration_notes'],
'People and admissions':['students','teachers','guardians','guardian_students','emergency_contacts','student_status_history','admission_applications'],
'Academic structure':['academic_years','terms','subjects','teacher_subjects','class_rooms','class_room_memberships','homeroom_assignments','rooms','rollover_records'],
'Scheduling and presence':['timetables','timetable_exceptions','exam_periods','exam_sessions','holidays','leave_requests','check_ins'],
'Attendance':['attendances','attendance_history','attendance_corrections','attendance_alerts','attendance_policy','absence_excuses'],
'Learning and grading':['enrollments','grades','grade_history','grading_scales','grade_bands','assessment_weights','grade_appeals','assignments','submissions','submission_attempts','attachments','assignment_grades'],
'Finance':['fee_structures','invoices','invoice_adjustments','payments','installments','payment_reminders','scholarships','student_scholarships'],
'Communication':['announcements','conversations','messages']}
assert sorted(sum(G.values(),[]))==sorted(tabs),set(tabs)^set(sum(G.values(),[]))
def edges(sub):
    seen=set();out=[]
    for a,_,b,_ in refs:
        if a in sub and b in sub and a!=b and (a,b) not in seen: seen.add((a,b)); out.append((a,b))
    return out
def esc(x): return x.replace('&','&amp;').replace('<','&lt;').replace('>','&gt;')
def short(t): return re.sub(r'\s+','',t).replace('character varying','varchar').replace('timestamp','timestamp')
def full(n):
    rows=''.join(f'<TR><TD ALIGN="LEFT" PORT="{c}"><FONT COLOR="{BLUE if pk else (MUTE if fk else INK)}">{"<B>" if pk else ""}{c}{"</B>" if pk else ""}</FONT></TD><TD ALIGN="LEFT"><FONT COLOR="{MUTE}" POINT-SIZE="10">{esc(short(t))}</FONT></TD></TR>' for c,t,pk,fk,nn in tabs[n])
    return f'<<TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="3"><TR><TD COLSPAN="2" BGCOLOR="{INK}" ALIGN="LEFT"><FONT COLOR="white"><B> {n} </B></FONT></TD></TR>{rows}</TABLE>>'
def card(n,keys):
    rows=''.join(f'<TR><TD ALIGN="LEFT"><FONT COLOR="{MUTE}" POINT-SIZE="11">{k}</FONT></TD></TR>' for k in keys)
    return f'<<TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="3"><TR><TD ALIGN="LEFT"><B>{n}</B></TD></TR>{rows}</TABLE>>'
# detailed
PAL=['#1d1d1f','#0071e3','#34a853','#b45309','#7c3aed','#be185d','#0e7490','#6b7280']
gcol={t:PAL[i] for i,(g,ts) in enumerate(G.items()) for t in ts}
def full(n):
    rows=''.join(f'<TR><TD ALIGN="LEFT"><FONT COLOR="{BLUE if pk else (MUTE if fk else INK)}">{"<B>" if pk else ""}{c}{"</B>" if pk else ""}</FONT></TD><TD ALIGN="LEFT"><FONT COLOR="{MUTE}" POINT-SIZE="10">{esc(short(t))}</FONT></TD></TR>' for c,t,pk,fk,nn in tabs[n])
    return f'<<TABLE BORDER="0" CELLBORDER="0" CELLSPACING="0" CELLPADDING="3"><TR><TD COLSPAN="2" BGCOLOR="{gcol[n]}" ALIGN="LEFT"><FONT COLOR="white"><B> {n} </B></FONT></TD></TR>{rows}</TABLE>>'
legend=''.join(f'<TR><TD BGCOLOR="{PAL[i]}" WIDTH="14" HEIGHT="14"></TD><TD ALIGN="LEFT"> {g}</TD></TR>' for i,g in enumerate(G))
d=f'digraph erd {{\n{GRAPH}\nrankdir=LR; splines=true; label="School Management System — database schema (59 tables, Flyway V1–V63)"; ranksep=1.6; nodesep=0.3;\n'
d+=f'node [shape=box, style="filled", margin=0, fillcolor="white", color="{LINE}"]; edge [color="#a1a1a6", arrowhead=normal, arrowsize=0.6, penwidth=0.9];\n'
for t in tabs: d+=f'{t} [label={full(t)}];\n'
d+=f'legend [shape=plain, style="", label=<<TABLE BORDER="0" CELLSPACING="6">{legend}</TABLE>>];\n'
for a,b in edges(set(tabs)): d+=f'{a} -> {b}'+(' [color="#e1e1e6"]' if b=='users' else '')+';\n'
d+='}\n'
svg=render('sms-erd-full',d); print('full',to_webp(svg,'sms-erd-full',min_w=5000))
# overview
O={'People and accounts':['users','students','teachers','guardians','guardian_students','admission_applications'],
'Academic structure':['academic_years','terms','class_rooms','subjects'],
'Teaching and assessment':['enrollments','timetables','attendances','absence_excuses','grades','grade_appeals','assignments','submissions'],
'Finance':['invoices','payments','installments']}
keys={'users':['role · account status'],'students':['student number'],'teachers':[],'guardians':[],'guardian_students':['parent ↔ child link'],'admission_applications':['SUBMITTED → … → ENROLLED'],
'academic_years':['PLANNED → ACTIVE → CLOSED'],'terms':['registration window'],'subjects':[],'class_rooms':['grade level · capacity'],
'enrollments':['subject snapshot per term'],'timetables':['valid_from · valid_to'],'attendances':['PRESENT · ABSENT · LATE · EXCUSED'],'absence_excuses':['PENDING → APPROVED | REJECTED'],
'grades':['DRAFT → SUBMITTED → PUBLISHED → LOCKED'],'grade_appeals':['one pending per grade'],'assignments':[],'submissions':[],
'invoices':['amount + adjustments − payments'],'payments':['reversals instead of edits'],'installments':[]}
sub={t for ts in O.values() for t in ts}
keep=[(a,b) for a,b in edges(sub) if not (b=='users' and a not in('students','teachers','guardians','admission_applications')) and not (a,b) in [('admission_applications','users')]]
d=f'digraph ov {{\n{GRAPH}\nrankdir=LR; splines=spline; label="School Management System — database overview (core relationships)"; ranksep=1.2; nodesep=0.35;\nnode [shape=box, style="rounded,filled", fillcolor="white", color="{LINE}", margin="0.18,0.1"]; edge [color="#a1a1a6", arrowsize=0.7];\n'
for gi,(g,ts) in enumerate(O.items()):
    d+=f'subgraph cluster_{gi} {{ label="{g}"; labeljust=l; fontsize=16; style="rounded,filled"; fillcolor="{PANEL}"; color="{LINE}"; margin=16;\n'
    for t in ts: d+=f'  {t} [label={card(t,keys[t])}];\n'
    d+='}\n'
for a,b in keep: d+=f'{a} -> {b};\n'
d+='}\n'
svg=render('sms-erd-overview',d); print('ov',to_webp(svg,'sms-erd-overview',min_w=3200))
