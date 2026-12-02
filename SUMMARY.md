# School Management System — Project Summary

> Central source of truth for the backend's current state.
> Updated **2 December 2026**. The Phase 7 role and workflow refinement is committed (`94bb954`) and merged into `main` (merge commit `5698e14`); `development` is one merge commit behind `main`.
> **283 API operations · 59 controllers · 59 application tables · 63 Flyway migrations.**
> Phase 6 code (schema V60) was verified by the developer: **536 tests passed**. Phase 7 code (schema V63): **550 tests passed** in the build environment, with the 3 Actuator tests not run there. The developer's `./mvnw clean verify` for Phase 7, the GitHub Actions run and a signed-in walkthrough of every role are **still pending**. See sections 20, 23 and 24 and the [audit report](docs/AUDIT.md), section 8.

## 1. Project overview

A Spring Boot REST backend for a single school, covering accounts, student, teacher and guardian records, academic years and terms, admissions, student history, enrollment, timetables, exams, attendance, grades, transcripts, assignments, communication and fees. Four roles: `ADMIN`, `TEACHER`, `STUDENT`, `PARENT`. There is no frontend; Swagger UI is the demonstration interface.

## 2. Technology stack and versions

| Component | Version |
| --- | --- |
| Java (compile target) | 17 |
| Spring Boot | 4.1.1 |
| Spring Framework / Security / Data JPA | 7.0.9 / 7.1.1 / 4.1.1 |
| Hibernate ORM | 7.4.5.Final |
| Flyway | 12.4.0 |
| PostgreSQL | 16 (Compose); JDBC 42.7.13 |
| Redis | 7 (Compose); Lettuce 7.5.2 |
| jjwt | 0.12.6 |
| springdoc-openapi | 3.1.1 |
| OpenPDF | 1.3.30 |
| Build | Maven wrapper; Lombok annotation processing |
| Test (declared) | Spring Boot Test, Spring Security Test, Testcontainers |

Library versions are those resolved from the Maven dependency cache used for the 30 November 2026 test run.

## 3. System architecture

A layered, package-by-feature modular monolith.

```mermaid
flowchart LR
  Client[Swagger / Postman] --> Filter[JWT filter]
  Filter --> C[Controllers]
  C --> S[Services<br/>@PreAuthorize + ownership checks]
  S --> R[Spring Data repositories]
  R --> PG[(PostgreSQL)]
  S --> RD[(Redis: tokens)]
  S -- events --> L[Async listeners]
  L --> PG
  L --> SMTP[SMTP / Mailpit]
  Cron[Scheduled jobs] --> R
```

- Role checks are `@PreAuthorize` on **service interfaces**; record-level checks are in service implementations using `CurrentUserProvider`.
- Events (`GradePostedEvent`, `AnnouncementPublishedEvent`, `RolloverCompletedEvent`) are handled after the saving transaction commits.
- Service methods declare `@Transactional`; open-in-view is off, so database access ends with the service call.
- Notification email goes through a database queue (`email_outbox`) with retry.

## 4. Project structure

Base package `school_management_system.com.school_management_system` under `src/main/java`. Each feature package holds its controller, service, entity, repository, DTOs and exceptions.

`absence, academicyear, admission, announcement, assignment, attendance, auth, checkin, classroom, common (config, exception, logging, response, scheduling, security, time), dashboard, emergencycontact, enrollment, examperiod, examsession, feestructure, grade, gradeappeal, grading, guardian, holiday, invoice, leave, lifecycle, messaging, notification, report, rollover, room, schedule, student, subject, teacher, term, timetable, transcript, user`

Other: `src/main/resources/db/migration`, `src/test/java`, `src/test/resources`, `Dockerfile`, `.github/`, `postman/`, `docs/`, `schema.dbml`, `docker-compose.yml`.

## 5. Implemented feature inventory

Authentication with JWT and refresh tokens; password recovery and change; account provisioning; student, teacher, guardian, classroom and subject management; terms with registration windows; admin and self enrollment; weekly timetables; holidays; exam periods; subject attendance; leave requests; absence excuses; IP-restricted check-in/out; grades with bulk entry, review, publication, locking and history; grading scales, assessment weights, GPA and transcripts; academic years with closure; admissions; student numbers, emergency contacts, withdrawal, reactivation and classroom history; one-off lesson changes and substitutes; exam rooms and sessions; assignments with drafts, files, feedback and resubmission; PDF report cards; announcements; parent–teacher messaging; year-end rollover; fee structures with daily invoice generation; invoices, partial payments, adjustments, reversals, cancellation, receipt numbers and overdue flagging; admin, teacher, student and parent dashboards; class-performance and attendance reports; in-app notifications and email; attendance corrections, history, alerts, calendar and CSV export; scholarships and discounts, installment plans, PDF receipts and statements, financial reports and payment reminders.

Also: account suspension and session management, audit log, school settings, notification preferences and unread counts, email delivery status, a unified calendar and role dashboards.

Student and teacher CSV import and export.

Phase 7 added: administrator-started password reset; dated timetable slots that keep history; slot rosters; assignment progress and missing-work lists; sending assignment marks to the gradebook as draft grades; student grade appeals; rollover recorded per academic year; a fuller role dashboard.

**Not implemented** (see section 25): Excel (.xlsx) files; import of other record types.

## 6. Detailed business modules

### Authentication (`auth`)

- **Purpose:** Sign users in.
- **Functionality:** Email and password login returns an access token and a refresh token. Each refresh token works once. Logout ends the session. Password reset by an expiring emailed token. Repeated attempts are throttled. People see where they are signed in and can end those sessions. Administrators search accounts, suspend and reactivate them, and sign them out everywhere. Administrators can also start a password reset for an account: the old password stops working, every session ends and the owner receives a reset token by email.
- **Endpoints:** 14 under `/api/auth`, `/api/users`.
- **Roles used:** ADMIN; Public; Any signed-in.
- **Rules:** Access 15 min, refresh 7 days, reset 15 min; refresh and reset tokens stored hashed in Redis; a token version on the account invalidates old tokens; one session per sign-in, kept across refreshes, and ending it stops its access token; a suspended account can only be enabled by lifting the suspension; administrators cannot suspend themselves. An administrator reset is refused for your own, a disabled or a suspended account.
- **Tables:** users.
- **Depends on:** notification.
- **Status:** Working.

### User accounts (`user`)

- **Purpose:** Provision logins.
- **Functionality:** The four roles are `ADMIN`, `TEACHER`, `STUDENT`, and `PARENT`. Administrators create login accounts for existing teacher, student, and guardian profiles through `/api/users`. Guardian accounts use the `PARENT` role. A configured administrator account is seeded at startup if it is missing. Signed-in users can change their password by supplying the current one.
- **Endpoints:** 4 under `/api/users`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Email copied from profile; password min 8.
- **Tables:** users, students, teachers, guardians.
- **Depends on:** student, teacher, guardian.
- **Status:** Working. Accounts are created one at a time (bulk creation deferred).

### Students (`student`)

- **Purpose:** Student profiles.
- **Functionality:** Create, list, view, update, and delete profiles with name, email, date of birth, phone, classroom, and status. The directory defaults to `ACTIVE` and can show `GRADUATED` students. Students can update their own phone number.
- **Endpoints:** 9 under `/api/students`.
- **Roles used:** ADMIN; STUDENT; Any signed-in; ADMIN, TEACHER.
- **Rules:** Status ACTIVE or GRADUATED; classroom capacity enforced; teachers reach only their own students.
- **Tables:** students.
- **Depends on:** classroom.
- **Status:** Working. History is kept by the `lifecycle` module.

### Teachers (`teacher`)

- **Purpose:** Teacher profiles.
- **Functionality:** Manage teacher profiles and assign multiple subjects to a teacher. Teachers can update their own phone number. Subject assignments are used in scheduling, grading, attendance, and assignment permissions.
- **Endpoints:** 8 under `/api/teachers`.
- **Roles used:** ADMIN; TEACHER; Any signed-in.
- **Rules:** A teacher reaches a class through a timetable slot or as homeroom teacher, for subjects they are assigned. Contact details are hidden from students and parents.
- **Tables:** teachers, teacher_subjects.
- **Depends on:** subject.
- **Status:** Working.

### Guardians and parents (`guardian`)

- **Purpose:** Parent contacts and links.
- **Functionality:** Manage guardian contact records and link guardians to multiple students. These links determine the parent's dashboard, student record access, absence excuses, and messaging eligibility. The parent dashboard returns a summary for each linked child.
- **Endpoints:** 7 under `/api/guardians`, `/api/parents`.
- **Roles used:** ADMIN; ADMIN, TEACHER; PARENT.
- **Rules:** Links control parent access; teachers see only guardians of their own students.
- **Tables:** guardians, guardian_students.
- **Depends on:** student.
- **Status:** Working.

### Classrooms (`classroom`)

- **Purpose:** Classes.
- **Functionality:** Manage classroom names, grade levels, capacities, and optional homeroom teachers. Classroom assignments connect students to timetables, grade-level fees, and classroom workflows.
- **Endpoints:** 5 under `/api/classrooms`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Capacity cannot drop below the current headcount. Homeroom changes are kept by the `lifecycle` module.
- **Tables:** class_rooms.
- **Depends on:** teacher.
- **Status:** Working.

### Subjects (`subject`)

- **Purpose:** Subject catalogue.
- **Functionality:** Manage subject names, codes, and credit values. Subject responses include assigned teachers. Students can list subjects they have yet to enroll in for the current term.
- **Endpoints:** 6 under `/api/subjects`.
- **Roles used:** ADMIN; STUDENT; Any signed-in.
- **Rules:** Code unique. Renaming a subject or changing its credits does not change existing enrollments, report cards or GPAs.
- **Tables:** subjects.
- **Depends on:** teacher, enrollment.
- **Status:** Working.

### Academic terms (`term`)

- **Purpose:** Academic terms.
- **Functionality:** Administrators manage names and date ranges, choose the current term, and open or close registration. Activating a term clears the previous term's current flag.
- **Endpoints:** 9 under `/api/terms`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** End after start; exactly one current term at most (database enforced). A term with locked grades cannot move to another academic year if that would change its grading scale.
- **Tables:** terms.
- **Depends on:** —.
- **Status:** Working. Academic years and closure are in the `academicyear` module.

### Enrollment (`enrollment`)

- **Purpose:** Student–subject–term records.
- **Functionality:** Records link students, subjects, and terms with `ACTIVE`, `COMPLETED`, or `DROPPED` status. Administrators manage enrollment records. Active students can self-enroll while current-term registration is open. A student can enroll in each subject once per term and take it again in a later term. Historical enrollments remain editable after graduation.
- **Endpoints:** 6 under `/api/enrollments`.
- **Roles used:** ADMIN; STUDENT; Any signed-in.
- **Rules:** ACTIVE, COMPLETED, DROPPED; unique per student, subject, term. Each enrollment copies the subject code, name and credits when created, and reports and transcripts read that copy. Once grades or attendance exist, its student, subject and term cannot change.
- **Tables:** enrollments.
- **Depends on:** student, subject, term.
- **Status:** Working.

### Academic years (`academicyear`)

- **Purpose:** Group terms into school years and close them.
- **Functionality:** Create years, assign terms, activate one, check whether it can close, and close it.
- **Endpoints:** 9 under `/api/academic-years`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** No overlapping years; one active; a year closes only when active, it has terms, all have ended, none is current and no grade is waiting to be published. Closing completes active enrollments and makes grades, attendance, enrollments, terms, exam periods and weights of that year read-only.
- **Tables:** academic_years, terms.
- **Depends on:** term, enrollment, grade.
- **Status:** Working.

### Admissions (`admission`)

- **Purpose:** Applications before a student exists.
- **Functionality:** Record an application, review it, accept, reject or withdraw it, and create the student from an accepted one.
- **Endpoints:** 8 under `/api/admissions`.
- **Roles used:** ADMIN.
- **Rules:** Administrators only (no public form); one open application per email; enrolling checks classroom capacity.
- **Tables:** admission_applications.
- **Depends on:** student, classroom, academicyear.
- **Status:** Working.

### Student lifecycle (`lifecycle`)

- **Purpose:** What happened to a student over time.
- **Functionality:** Withdraw, reactivate and transfer; history of status, classrooms, enrollments; homeroom teacher history.
- **Endpoints:** 5 under `/api/classrooms`, `/api/students`.
- **Roles used:** ADMIN; Any signed-in; ADMIN, TEACHER.
- **Rules:** Withdrawal disables the account and keeps every record; subjects of finished terms become completed, running ones dropped. A student with history cannot be deleted.
- **Tables:** student_status_history, class_room_memberships, homeroom_assignments.
- **Depends on:** student, classroom, enrollment, auth.
- **Status:** Working. History before V51 starts on the migration date and is marked as backfilled.

### Emergency contacts (`emergencycontact`)

- **Purpose:** Who to call.
- **Functionality:** Ordered contacts per student.
- **Endpoints:** 4 under `/api/students`.
- **Roles used:** Any signed-in; ADMIN.
- **Rules:** Administrators write; the student, linked parents and the student's teachers read.
- **Tables:** emergency_contacts.
- **Depends on:** student.
- **Status:** Working.

### Lesson changes and schedule (`schedule`)

- **Purpose:** What actually happens on a date.
- **Functionality:** Dated schedule combining the weekly timetable, holidays and one-off cancellations, moves and substitutions; roster for a substitute. The teacher of a weekly slot can fetch the class list for a date, with attendance already taken.
- **Endpoints:** 5 under `/api/schedule`.
- **Roles used:** Any signed-in; ADMIN; ADMIN, TEACHER.
- **Rules:** Range up to 31 days; clashes are refused, including with exams and teacher leave; only future changes can be undone; a substitute may take attendance for that lesson date only; families are notified.
- **Tables:** timetable_exceptions.
- **Depends on:** timetable, holiday, notification.
- **Status:** Working.

### Rooms (`room`)

- **Purpose:** Exam rooms.
- **Functionality:** Create, rename and remove rooms with a seat count.
- **Endpoints:** 4 under `/api/rooms`.
- **Roles used:** Any signed-in; ADMIN.
- **Rules:** Unique name; capacity cannot fall below what scheduled exams need.
- **Tables:** rooms.
- **Depends on:** examsession.
- **Status:** Working.

### Exam sessions (`examsession`)

- **Purpose:** Who sits what, where and when.
- **Functionality:** Schedule a subject for a classroom inside an exam period, with a room and optional invigilator.
- **Endpoints:** 4 under `/api/exam-sessions`.
- **Roles used:** Any signed-in; ADMIN.
- **Rules:** Date inside the period; room large enough; no classroom, room or invigilator overlap (database); the invigilator and room must also be free of lessons held that date, and the invigilator not on approved leave. The sitting replaces the class's own weekly lesson at that time (shown as `REPLACED_BY_EXAM`). Students and parents see only their classrooms.
- **Tables:** exam_sessions.
- **Depends on:** examperiod, room, classroom, teacher.
- **Status:** Working.

### Timetables (`timetable`)

- **Purpose:** Weekly schedule.
- **Functionality:** Administrators manage recurring slots with weekday, start time, end time, room label, classroom, subject, and teacher. Schedules can be retrieved by teacher or classroom. The service validates time order and teacher qualifications and checks for overlapping slots for the same teacher or classroom. A slot may have a first and last date. Ending a slot keeps it on record; ended slots are hidden from the teacher and classroom lists unless `includeEnded=true`.
- **Endpoints:** 8 under `/api/timetables`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** No overlap per teacher, classroom or room (code and database). A saved slot may not run over an upcoming exam or changed lesson; a slot with upcoming changes cannot be moved or deleted until they are removed. Slots clash only when their dates overlap. A slot can be ended from yesterday onwards and only shortened; ended slots cannot be changed or deleted. Teachers reach a class only through slots in force today (or as homeroom teacher).
- **Tables:** timetables.
- **Depends on:** classroom, subject, teacher.
- **Status:** Working.

### Holidays (`holiday`)

- **Purpose:** Non-school days.
- **Functionality:** Administrators manage named holiday date ranges with optional descriptions.
- **Endpoints:** 5 under `/api/holidays`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** End not before start; attendance cannot be recorded on a holiday; a holiday is refused over upcoming exams, moved lessons or substitutions.
- **Tables:** holidays.
- **Depends on:** —.
- **Status:** Working.

### Exam periods (`examperiod`)

- **Purpose:** Exam windows.
- **Functionality:** Administrators manage named exam periods by term and exam type. Date ranges must fit within the term. Lists can be filtered by term.
- **Endpoints:** 5 under `/api/exam-periods`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Must fit inside term.
- **Tables:** exam_periods.
- **Depends on:** term.
- **Status:** Working. Sittings are in the `examsession` module.

### Subject attendance (`attendance`)

- **Purpose:** Per-subject attendance.
- **Functionality:** Teachers and administrators record attendance against student enrollments, individually or in bulk. Statuses are `PRESENT`, `ABSENT`, `LATE`, and `EXCUSED`. Each bulk request covers one subject and date. Teacher writes are checked against assigned subjects.
- **Endpoints:** 7 under `/api/attendances`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN.
- **Rules:** PRESENT, ABSENT, LATE, EXCUSED; unique per enrollment and date; no future, holiday or out-of-term dates; classroom remembered; changes and deletions are kept in history; an optional edit window sends teachers to corrections.
- **Tables:** attendances, attendance_history.
- **Depends on:** enrollment.
- **Status:** Working.

### Attendance rules and alerts (`attendancepolicy`)

- **Purpose:** Configurable alerts.
- **Functionality:** The administrator sets whether parents hear about absences, the absence and lateness thresholds, and how long teachers may edit a record. Alerts are written in the same transaction as the attendance; email goes through the queue.
- **Endpoints:** 2 under `/api/attendance-policy`.
- **Roles used:** ADMIN, TEACHER; ADMIN.
- **Rules:** One absence notice per student per day, only for dates in the last 7 days; one threshold alert per student, kind and term, to guardians and the homeroom teacher; defaults are 5 absences and 5 late arrivals, no edit limit.
- **Tables:** attendance_policy, attendance_alerts.
- **Depends on:** attendance, guardian, notification.
- **Status:** Working.

### Attendance corrections (`attendancecorrection`)

- **Purpose:** Request and approve changes.
- **Functionality:** Students and parents ask for their own records, teachers for lessons they record. Nothing changes until approval. Every change to a record is kept in its history.
- **Endpoints:** 6 under `/api/attendance-corrections`.
- **Roles used:** Any signed-in; ADMIN, TEACHER.
- **Rules:** `PENDING → APPROVED, REJECTED or CANCELLED`; one pending request per record; PRESENT, ABSENT or LATE only; teachers cannot decide teacher requests; approval fails if the record changed meanwhile; deleting a record cancels its request.
- **Tables:** attendance_corrections, attendance_history.
- **Depends on:** attendance, notification, academicyear.
- **Status:** Working.

### Attendance summaries and reports (`attendancesummary`)

- **Purpose:** Read attendance.
- **Functionality:** Totals by subject, a monthly calendar with holidays, a list of students at a threshold, and a CSV export for a classroom.
- **Endpoints:** 4 under `/api/attendance-reports`, `/api/students`.
- **Roles used:** Any signed-in; ADMIN, TEACHER.
- **Rules:** Teachers see their own subjects, homeroom teachers the whole class; export is for administrators and the homeroom teacher, up to 366 days.
- **Tables:** (reads attendances, holidays).
- **Depends on:** attendance, holiday, attendancepolicy.
- **Status:** Working.

### Leave requests (`leave`)

- **Purpose:** Leave workflow.
- **Functionality:** Students and teachers can submit a date range and reason, view their request history, and cancel their own pending requests. Administrators review requests, and homeroom teachers can approve or reject requests for students in their classroom. Decisions can include a review note and trigger an in-app notification.
- **Endpoints:** 6 under `/api/leave-requests`.
- **Roles used:** STUDENT, TEACHER; ADMIN, TEACHER.
- **Rules:** Only PENDING can change. A teacher's leave cannot be approved while they still cover or invigilate in those dates. Rejection needs a note, which is sent to the requester.
- **Tables:** leave_requests.
- **Depends on:** student, teacher, notification.
- **Status:** Working.

### Absence excuses (`absence`)

- **Purpose:** Parent excuses.
- **Functionality:** Parents can request an excuse for a linked child for dates up through today and track the decision. Administrators and the child's homeroom teacher can review pending requests. Approval changes existing `ABSENT` records in the selected range to `EXCUSED` and records how many entries changed. On submission, the homeroom teacher can receive an in-app notification. The parent receives the decision in-app.
- **Endpoints:** 5 under `/api/absence-excuses`.
- **Roles used:** PARENT; ADMIN, TEACHER.
- **Rules:** Approval records how many rows changed. Rejection needs a note, which is sent to the parent. Parents see only requests for children still linked to them.
- **Tables:** absence_excuses, attendances.
- **Depends on:** guardian, attendance, notification.
- **Status:** Working.

### Check-in and check-out (`checkin`)

- **Purpose:** On-site presence.
- **Functionality:** Students and teachers can start and end on-site sessions from configured IP ranges. The server records arrival and departure times and source IPs. Users can have one open session at a time and view their own paginated history. Administrators can view all sessions. These sessions are stored separately from subject attendance.
- **Endpoints:** 4 under `/api/check-ins`.
- **Roles used:** STUDENT, TEACHER; ADMIN.
- **Rules:** Source IP must be in app.checkin.allowed-networks; uses socket address, forwarded headers not trusted.
- **Tables:** check_ins.
- **Depends on:** student, teacher.
- **Status:** Working.

### Grades (`grade`)

- **Purpose:** Scores and their review.
- **Functionality:** Single and bulk entry; draft, submit, publish, return, lock and unlock; correction history; notifications when a grade becomes visible or its score changes. Returning a grade notifies the person who entered it.
- **Endpoints:** 12 under `/api/grades`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN.
- **Rules:** New grades are published at once unless `draft` is sent or `app.grades.initial-status=DRAFT`. Teachers submit; administrators publish, return, lock and unlock (all-or-nothing batches). Families see published and locked grades only. Correcting a published grade needs a reason; with compulsory review, teachers cannot correct it. Only unpublished grades can be deleted. One per enrollment, exam type and date.
- **Tables:** grades, grade_history.
- **Depends on:** enrollment, grading, notification, academicyear.
- **Status:** Working.

### Grade appeals (`gradeappeal`)

- **Purpose:** Let a student question a published grade.
- **Functionality:** A student appeals their own visible grade with a reason and may withdraw it. An administrator, or a teacher who may record that grade, accepts or rejects it with a note, and the student is notified.
- **Endpoints:** 5 under `/api/grade-appeals`.
- **Roles used:** STUDENT; ADMIN, TEACHER; Any signed-in.
- **Rules:** One pending appeal per grade; the academic year must be open. A decision never changes a grade: corrections use the grade workflow.
- **Tables:** grade_appeals.
- **Depends on:** grade, notification.
- **Status:** Working. Teachers see new appeals as a dashboard count; no notification is sent to them.

### Grading setup (`grading`)

- **Purpose:** Turn scores into results.
- **Functionality:** A default letter scale, optional scales per academic year, and assessment weights per term or per subject in a term.
- **Endpoints:** 7 under `/api/grading-scales`, `/api/terms`.
- **Roles used:** Any signed-in; ADMIN.
- **Rules:** Scales need a band starting at 0 and points that never fall as scores rise. Weights total 100. Published grades keep their letter; closed years keep their scale when the default changes. A scale or weights used by locked grades cannot change until they are unlocked. Default: A ≥90 (4.0), B ≥80 (3.0), C ≥70 (2.0), D ≥60 (1.0), F.
- **Tables:** grading_scales, grade_bands, assessment_weights.
- **Depends on:** academicyear, term, subject.
- **Status:** Working.

### Transcripts (`transcript`)

- **Purpose:** Results across all terms.
- **Functionality:** JSON and PDF transcript with subject results, term GPA and cumulative GPA.
- **Endpoints:** 4 under `/api/students`.
- **Roles used:** Any signed-in.
- **Rules:** Published grades only. Subject score is the weighted mean (plain mean without weights); missing weighted types are left out and the result is marked incomplete. GPA is weighted by the credits copied onto each enrollment (blank counted as 1, 0 is excluded). Dropped subjects are listed but not counted. Students, linked parents, the homeroom teacher and administrators.
- **Tables:** (reads enrollments, grades, assessment_weights).
- **Depends on:** grade, grading.
- **Status:** Working.

### Assignments and submissions (`assignment`)

- **Purpose:** Homework.
- **Functionality:** Administrators and eligible teachers create and update assignments with subject, teacher, title, description, and due date. Student lists are based on active enrollments, and teacher lists are based on assigned subjects. An assignment can be saved as a draft and published later; publishing notifies enrolled students. Students submit text and may add files. Teachers give feedback and, when the assignment has a maximum score, a score, or return the work for another attempt with an optional new date. Earlier attempts are kept. Students and linked parents read results. Administrators can delete an assignment nobody has handed in. Progress lists show each assignment of a student as not submitted, overdue, submitted, late, returned or graded; teachers list who has not handed in. The author or an administrator can send marks to the gradebook.
- **Endpoints:** 23 under `/api/assignments`, `/api/students`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN; STUDENT; ADMIN, STUDENT, PARENT.
- **Rules:** `DRAFT → PUBLISHED`; drafts visible to their author and administrators only; one submission per student, another attempt only after it is returned (`SUBMITTED → RETURNED or GRADED`); requires an active enrollment; LATE after the due or resubmission date, also when a file is added late; scores never above the maximum; up to 5 files per assignment and per attempt; allowed types pdf, png, jpg, txt, docx, xlsx, pptx, checked against content; students change files only while work awaits review. The gradebook step creates or updates only `DRAFT` grades, never publishes, is safe to repeat and reports what it skipped and why.
- **Tables:** assignments, submissions, submission_attempts, attachments, assignment_grades.
- **Depends on:** subject, teacher, enrollment, grade, notification.
- **Status:** Working.

### Reports and report cards (`report`)

- **Purpose:** Analytics and PDF.
- **Functionality:** Grade counts and average scores per subject for a selected classroom, plus attendance rates by classroom over a selected date range. Students download their own report card for a selected term. Teachers and administrators can request a report card by student ID. The PDF includes published grades, subject results (weighted when weights are set) and an overall average.
- **Endpoints:** 2 under `/api/reports`.
- **Roles used:** ADMIN, TEACHER.
- **Rules:** Published grades only; 2 decimals; attendance rate counts PRESENT only; results stay with the classroom where they were earned. Class performance is also open to the homeroom teacher of that class; a linked parent may download a child's report card.
- **Tables:** (reads grades, attendances, enrollments).
- **Depends on:** grade, attendance, term.
- **Status:** Working.

### Announcements (`announcement`)

- **Purpose:** School notices.
- **Functionality:** Administrators can publish to everyone, teachers, students, parents, or a specific classroom. Homeroom teachers can publish to their own classroom and edit or delete notices they authored. The personal feed uses role and classroom links to determine visibility. Pinned notices appear first, followed by newest-first ordering. New notices create in-app notifications for the selected audience.
- **Endpoints:** 6 under `/api/announcements`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN.
- **Rules:** Audience: everyone, teachers, students, parents, classroom.
- **Tables:** announcements.
- **Depends on:** classroom, notification.
- **Status:** Working.

### Parent–teacher messaging (`messaging`)

- **Purpose:** Parent–teacher threads.
- **Functionality:** A parent and a teacher of the child exchange messages about that child, with read markers. A conversation closes when the parent link or teaching relationship ends.
- **Endpoints:** 6 under `/api/conversations`.
- **Roles used:** PARENT, TEACHER; ADMIN, PARENT, TEACHER; PARENT.
- **Rules:** Only homeroom or timetabled teachers of the child.
- **Tables:** conversations, messages.
- **Depends on:** guardian, teacher, student, timetable.
- **Status:** Working.

### Year-end rollover (`rollover`)

- **Purpose:** Promotion and graduation.
- **Functionality:** Preview: An administrator maps current classrooms to next-year classrooms, identifies graduating classrooms, and selects students who will stay. The preview shows promotion, graduation, and held-back counts, capacity issues, and warnings about populated classrooms omitted from the plan. Execute: The service recalculates the plan, checks capacity, and applies it in one database transaction. Promoted students move to the destination classroom. Graduates receive `GRADUATED` status and are detached from their classroom while retaining their records. Students and linked guardians can receive promotion or graduation notifications after the transaction commits.
- **Endpoints:** 2 under `/api/rollover`.
- **Roles used:** ADMIN.
- **Rules:** Each student is processed once per cycle. The cycle is the academic year being finished (`academicYearId`, or the recent year when left out); planned years are refused. Without a suitable year the old calendar-year cycle applies. Graduates become GRADUATED and leave the classroom.
- **Tables:** students, rollover_records.
- **Depends on:** classroom, notification.
- **Status:** Working.

### Fee structures (`feestructure`)

- **Purpose:** Fee definitions.
- **Functionality:** Administrators maintain fee descriptions and amounts by grade level and term. A daily job creates missing invoices for students in matching grade levels for the current term. Generated invoices are due at the end of the term.
- **Endpoints:** 5 under `/api/fee-structures`.
- **Roles used:** ADMIN.
- **Rules:** Daily job creates missing invoices for current term and applies scholarships to them.
- **Tables:** fee_structures.
- **Depends on:** term.
- **Status:** Working.

### Invoices and payments (`invoice`)

- **Purpose:** Billing.
- **Functionality:** Administrators create invoices and record cash, bank transfer or card payments with receipt numbers. Mistakes are corrected with reversals and adjustments; an unpaid invoice can be cancelled. A daily job flags overdue invoices and notifies once. Students and parents view their own invoices and history.
- **Endpoints:** 11 under `/api/invoices`.
- **Roles used:** ADMIN; ADMIN, STUDENT, PARENT.
- **Rules:** Balance = amount + adjustments - payments; paid history is never deleted; amount and student are frozen once money is recorded; payments are locked per invoice; Idempotency-Key supported.
- **Tables:** invoices, payments, invoice_adjustments.
- **Depends on:** student, feestructure, notification.
- **Status:** Working.

### Scholarships and discounts (`scholarship`)

- **Purpose:** Reduce fees.
- **Functionality:** The administrator defines percentage or fixed awards and gives them to students. The fee job applies them to new invoices; an existing invoice can be updated on request.
- **Endpoints:** 7 under `/api/invoices`, `/api/scholarships`, `/api/students`.
- **Roles used:** ADMIN; ADMIN, STUDENT, PARENT.
- **Rules:** Valid on the invoice issue date; each award reduces an invoice once; never below what is paid; revoking keeps earlier reductions.
- **Tables:** scholarships, student_scholarships.
- **Depends on:** invoice, student.
- **Status:** Working.

### Installment plans (`installment`)

- **Purpose:** Pay in parts.
- **Functionality:** An invoice can be split into 2 to 24 dated parts. Payments fill the oldest part first and the invoice due date follows the next unpaid part, so overdue flags and reminders work per part.
- **Endpoints:** 3 under `/api/invoices`.
- **Roles used:** ADMIN, STUDENT, PARENT; ADMIN.
- **Rules:** Parts must add up to the total with increasing dates; later adjustments change the last parts; replaced plans are kept; the due date and amount are locked while a plan exists.
- **Tables:** installments.
- **Depends on:** invoice.
- **Status:** Working.

### Receipts, statements, reports and reminders (`finance`)

- **Purpose:** Financial documents and reporting.
- **Functionality:** PDF receipts and reversal notes, account statements (JSON and PDF), outstanding balances by age, collections, revenue, lookup by payment reference, CSV exports, and reminders before money is due.
- **Endpoints:** 10 under `/api/finance`, `/api/invoices`, `/api/students`.
- **Roles used:** ADMIN; ADMIN, STUDENT, PARENT.
- **Rules:** Reports are for administrators; families read their own receipts and statements; each invoice due date is reminded once (default 3 days before).
- **Tables:** payment_reminders (reads invoices, payments, invoice_adjustments).
- **Depends on:** invoice, installment, notification.
- **Status:** Working.

### Audit log (`audit`)

- **Purpose:** Who changed what.
- **Functionality:** Every POST, PUT, PATCH, DELETE and CSV export that reaches a controller is recorded with the user, role, route, path values, result status, address and request ID. Administrators search it.
- **Endpoints:** 1 under `/api/audit-log`.
- **Roles used:** ADMIN.
- **Rules:** No request or response bodies; token refresh is skipped; changes and CSV exports are recorded; requests rejected before reaching a controller (not signed in, URL rules) are not recorded; entries cannot be edited or deleted through the API. Kept forever unless `app.audit.retention-days` is set (at least 90).
- **Tables:** audit_log.
- **Depends on:** auth.
- **Status:** Working.

### School settings (`settings`)

- **Purpose:** Name and contact details.
- **Functionality:** The school name, address, phone, email, currency code and document footer appear on report cards, transcripts, receipts and statements.
- **Endpoints:** 2 under `/api/school-settings`.
- **Roles used:** Any signed-in; ADMIN.
- **Rules:** Any signed-in user reads; the administrator replaces; the currency is a label only and converts nothing.
- **Tables:** school_settings.
- **Depends on:** —.
- **Status:** Working.

### Dashboards (`dashboard`)

- **Purpose:** Overviews.
- **Functionality:** `/api/dashboard` gives each role its unread count, work waiting (decisions for administrators, submissions and drafts for teachers, assignments due or returned for students and parents), outstanding balance where relevant, and the next seven days. The administrator summary has active student count, teacher and classroom totals, active enrollments this term, overdue invoice count and total face value, and the current week's attendance rate. The overview also gives today's lessons, a student summary (attendance, work due and overdue, balance, next payment, recent grades, GPA) and, for staff, grades awaiting action, appeals, attendance alerts and lessons without attendance.
- **Endpoints:** 2 under `/api/admin`, `/api/dashboard`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Overdue total is the outstanding balance of overdue invoices.
- **Tables:** (reads many).
- **Depends on:** invoice, attendance, enrollment.
- **Status:** Working.

### Notifications and email (`notification`)

- **Purpose:** Inbox and email.
- **Functionality:** Personal in-app notifications with unread list, unread count and mark-all-read. Each person switches in-app messages and notification email on or off per category. Email is queued in the database and retried with growing delays; administrators see delivery status and retry failed messages.
- **Endpoints:** 9 under `/api/email-deliveries`, `/api/notification-preferences`, `/api/notifications`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Categories ACADEMIC, ATTENDANCE, FINANCE, ANNOUNCEMENT, MESSAGE, GENERAL, all on by default; muted notices are not stored; only failed email can be retried; message text is never returned; password reset email is sent directly, never stored and cannot be muted.
- **Tables:** in_app_notifications, email_outbox, notification_preferences.
- **Depends on:** all publishers.
- **Status:** Working; no push or SMS, and no automatic clean-up of old notifications.

### Calendar (`calendar`)

- **Purpose:** One view of dates.
- **Functionality:** Holidays, exam periods, exam sessions, assignment deadlines, payment due dates and, on request, lessons, for up to 31 days.
- **Endpoints:** 1 under `/api/calendar`.
- **Roles used:** Any signed-in.
- **Rules:** Limited to what the caller may see; teachers get deadlines of their own assignments; payment dates only for students and parents; LESSON only when listed in `types`.
- **Tables:** (reads holidays, exam_periods, exam_sessions, assignments, invoices, timetables).
- **Depends on:** holiday, examperiod, examsession, schedule, assignment, invoice.
- **Status:** Working.

### CSV import and export (`bulk`)

- **Purpose:** Move many records at once.
- **Functionality:** Imports students and teachers from CSV, with a check-only mode (the default), a report naming every bad row and column, and downloadable templates. Exports students (by status or classroom) and teachers using the same column names.
- **Endpoints:** 6 under `/api/exports`, `/api/imports`.
- **Roles used:** ADMIN.
- **Rules:** Administrators only. All rows or none; UTF-8; at most 500 rows and 1 MB; unknown columns are refused; emails must be new among students (or teachers) and unique in the file; classroom seats are counted under a lock; export-only columns (id, status, classRoom) are ignored on import. Imported people get no login account.
- **Tables:** (writes students and their history, teachers).
- **Depends on:** student, teacher, classroom.
- **Status:** Working.

## 7. Roles and permissions matrix

Number of operations in each module that the role may call at role level. Record-level limits apply on top (section 8).

| Module | ADMIN | TEACHER | STUDENT | PARENT |
| --- | --- | --- | --- | --- |
| Authentication | 14/14 | 8/14 | 8/14 | 8/14 |
| User accounts | 4/4 | 1/4 | 1/4 | 1/4 |
| Students | 6/9 | 3/9 | 4/9 | 2/9 |
| Teachers | 6/8 | 4/8 | 2/8 | 2/8 |
| Guardians and parents | 6/7 | 2/7 | 0/7 | 1/7 |
| Classrooms | 5/5 | 2/5 | 2/5 | 2/5 |
| Subjects | 5/6 | 2/6 | 3/6 | 2/6 |
| Academic terms | 9/9 | 3/9 | 3/9 | 3/9 |
| Enrollment | 5/6 | 2/6 | 3/6 | 2/6 |
| Academic years | 9/9 | 2/9 | 2/9 | 2/9 |
| Admissions | 8/8 | 0/8 | 0/8 | 0/8 |
| Student lifecycle | 5/5 | 2/5 | 1/5 | 1/5 |
| Emergency contacts | 4/4 | 1/4 | 1/4 | 1/4 |
| Lesson changes and schedule | 5/5 | 3/5 | 1/5 | 1/5 |
| Rooms | 4/4 | 1/4 | 1/4 | 1/4 |
| Exam sessions | 4/4 | 1/4 | 1/4 | 1/4 |
| Timetables | 8/8 | 4/8 | 4/8 | 4/8 |
| Holidays | 5/5 | 2/5 | 2/5 | 2/5 |
| Exam periods | 5/5 | 2/5 | 2/5 | 2/5 |
| Subject attendance | 7/7 | 6/7 | 2/7 | 2/7 |
| Attendance rules and alerts | 2/2 | 1/2 | 0/2 | 0/2 |
| Attendance corrections | 6/6 | 6/6 | 4/6 | 4/6 |
| Attendance summaries and reports | 4/4 | 4/4 | 2/4 | 2/4 |
| Leave requests | 3/6 | 6/6 | 3/6 | 0/6 |
| Absence excuses | 3/5 | 3/5 | 0/5 | 2/5 |
| Check-in and check-out | 1/4 | 3/4 | 3/4 | 0/4 |
| Grades | 12/12 | 7/12 | 2/12 | 2/12 |
| Grade appeals | 3/5 | 3/5 | 3/5 | 1/5 |
| Grading setup | 7/7 | 2/7 | 2/7 | 2/7 |
| Transcripts | 4/4 | 4/4 | 4/4 | 4/4 |
| Assignments and submissions | 19/23 | 16/23 | 12/23 | 8/23 |
| Reports and report cards | 2/2 | 1/2 | 0/2 | 0/2 |
| Announcements | 6/6 | 5/6 | 2/6 | 2/6 |
| Parent–teacher messaging | 2/6 | 5/6 | 0/6 | 6/6 |
| Year-end rollover | 2/2 | 0/2 | 0/2 | 0/2 |
| Fee structures | 5/5 | 0/5 | 0/5 | 0/5 |
| Invoices and payments | 11/11 | 0/11 | 4/11 | 4/11 |
| Scholarships and discounts | 7/7 | 0/7 | 1/7 | 1/7 |
| Installment plans | 3/3 | 0/3 | 1/3 | 1/3 |
| Receipts, statements, reports and reminders | 10/10 | 0/10 | 3/10 | 3/10 |
| Audit log | 1/1 | 0/1 | 0/1 | 0/1 |
| School settings | 2/2 | 1/2 | 1/2 | 1/2 |
| Dashboards | 2/2 | 1/2 | 1/2 | 1/2 |
| Notifications and email | 9/9 | 7/9 | 7/9 | 7/9 |
| Calendar | 1/1 | 1/1 | 1/1 | 1/1 |
| CSV import and export | 6/6 | 0/6 | 0/6 | 0/6 |

Counts include public and any-signed-in operations.

## 8. Business rules and workflows

**Record-level access**

| Data | Student | Parent | Teacher | Admin |
| --- | --- | --- | --- | --- |
| Profile, enrollment (read) | Own | Linked children | Own students | All |
| Grades, attendance (read) | Own | Linked children | Own subjects in own classes; homeroom teachers see every subject of their class | All |
| Grades, attendance (write) | — | — | Own subjects in own classes | All |
| Invoices and payments, receipts, statements, installments | Read own | Read linked children | No access | All |
| Scholarship awards | Read own | Read linked children | No access | All |
| Financial reports | — | — | — | All |
| Assignments and their files | Published, enrolled subjects | Published, children's subjects | Own (including drafts); published in own subjects | All |
| Submissions and their files | Submit and read own | Read children's | Author: all; others: assigned classes. Review those | All |
| Accounts, suspension, audit log | — | — | — | All |
| Own sessions | View and end | View and end | View and end | View and end, and for any account |
| School settings | Read | Read | Read | Read and replace |
| Notifications and preferences | Own | Own | Own | Own, plus email delivery status |
| Calendar and dashboard | Own dates and work | Children's dates and work | Own assignments and lessons | School-wide |
| CSV import and export of students and teachers | — | — | — | Yes |
| Attendance corrections | Request own | Request for children | Request and decide for own lessons (not teacher requests) | All |
| Transcript | Own | Linked children | Homeroom class only | All |
| Report card | Own | Linked children | Homeroom class only | All |
| Class performance report | — | — | Homeroom class only | All |
| Grade appeals | Create, read and withdraw own | — | Read and decide for grades they may record | Read and decide all |
| Gradebook step | — | — | Own assignments | All |
| Assignments (write) | — | — | Own only | All |
| Leave and excuse review | — | — | Homeroom students | All |
| Conversations | — | Own, while still linked | Own, while still teaching the child | Read all |
| Announcements | Visible feed | Visible feed | Write to homeroom class | All |

**Policy decisions made during Phase 1**

- Teacher reach is by class (`app.security.teacher-scope=CLASSROOM`): a timetable slot or homeroom is required. `SUBJECT` restores the older, wider rule.
- A timetable slot counts for access only while it is in force.
- Changing or resetting a password signs out every device.
- Rejecting a reused refresh token does not sign out the account.
- A cancelled generated fee invoice still counts as billed, so the nightly job does not recreate it.
- Rows that already broke a new rule are kept, flagged and listed in `data_migration_notes`; older duplicate grades are listed but left out of averages and transcripts.

**Workflows**

- Leave: `PENDING → APPROVED | REJECTED | CANCELLED`.
- Absence excuse: `PENDING → APPROVED | REJECTED`; approval changes `ABSENT` to `EXCUSED`.
- Enrollment: `ACTIVE`, `COMPLETED`, `DROPPED`; transitions are not restricted.
- Student: `ACTIVE → WITHDRAWN → ACTIVE`; `ACTIVE → GRADUATED` by rollover.
- Academic year: `PLANNED → ACTIVE → CLOSED` (final).
- Admission: `SUBMITTED → UNDER_REVIEW → ACCEPTED → ENROLLED`, or `REJECTED` / `WITHDRAWN`.
- Grade: `DRAFT → SUBMITTED → PUBLISHED → LOCKED`; return sends submitted or published back to draft; unlock reopens a locked grade.
- Invoice: `UNPAID → PARTIALLY_PAID → PAID`; the daily job sets `OVERDUE`, which a part payment does not clear; `CANCELLED` only when nothing is paid.
- Attendance correction: `PENDING → APPROVED | REJECTED | CANCELLED`.
- Assignment: `DRAFT → PUBLISHED`. Submission: `SUBMITTED → GRADED | RETURNED`; `RETURNED → SUBMITTED` (new attempt).
- Rollover: preview, then execute once per academic year; capacity checked; held-back students stay.
- Grade appeal: `PENDING → ACCEPTED | REJECTED | WITHDRAWN`.
- Timetable slot: in force between its optional dates; ending keeps the row.
- History is protected: enrollments keep their own subject snapshot; graded or attended enrollments and rules behind locked grades cannot be changed (409).
- Dated bookings are protected: timetable, exams, lesson changes, holidays and teacher leave refuse changes that would clash (409).
- Assignment marks reach the gradebook only as draft grades, so the normal approval applies.
- Letter grades come from the grading scale of the term's academic year, otherwise the default scale.

## 9. API endpoint inventory

Generated from the live OpenAPI document and the role annotations in source. All paths except the four public authentication routes require `Authorization: Bearer <access token>`.

- Successful operations return HTTP 200. Errors use `{status, error, message, errors?, requestId}`; the same ID is in the `X-Request-Id` header.
- Changed by Phase 1 (may break old clients): new 400, 403, 409 and 429 answers; teachers lost finance access and are limited to their own classes; page size is capped.
- Paged lists take `page` (1-based, default 1) and `size` (default 10, 1 to 100) in a stable order and return `{data, metadata}`.
- Field validation uses Jakarta Bean Validation. Text fields are limited to their column sizes, and a chosen password to 72 bytes (the most bcrypt hashes; a Khmer letter takes three).

### Authentication

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/users` | Search accounts | ADMIN | role?; suspended?; email?; page?; size? | Page<AccountResponse> |
| PATCH | `/api/users/{userId}/suspend` | Suspend an account and end its sessions | ADMIN | SuspendAccountRequest {reason} | AccountResponse |
| PATCH | `/api/users/{userId}/reactivate` | Lift a suspension | ADMIN | — | AccountResponse |
| POST | `/api/users/{userId}/password-reset` | 202. Void the password, end sessions, email a reset token | ADMIN | — | Empty body |
| GET | `/api/users/{userId}/sessions` | Where an account is signed in | ADMIN | — | SessionResponse[] |
| DELETE | `/api/users/{userId}/sessions` | Sign an account out everywhere | ADMIN | — | Empty body |
| POST | `/api/auth/login` | Issue access and refresh tokens; disabled users rejected; 429 after repeated failures | Public | LoginRequest {email, password} | TokenResponse |
| POST | `/api/auth/refresh` | Rotate the token pair; each refresh token works once | Public | RefreshRequest {refreshToken} | TokenResponse |
| POST | `/api/auth/logout` | Revoke the submitted refresh token | Any signed-in | RefreshRequest {refreshToken} | Empty body |
| POST | `/api/auth/forgot-password` | Email a reset token; always the same answer; throttled | Public | ForgotPasswordRequest {email} | Empty body |
| POST | `/api/auth/reset-password` | Set a new password (min 8) with a token; signs out everywhere; throttled | Public | ResetPasswordRequest {token, newPassword} | Empty body |
| GET | `/api/users/me/sessions` | Where you are signed in | Any signed-in | — | SessionResponse[] |
| DELETE | `/api/users/me/sessions/{sessionId}` | End one of your sessions | Any signed-in | — | Empty body |
| DELETE | `/api/users/me/sessions` | Sign out your other sessions | Any signed-in | — | Empty body |

### User accounts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/users/teacher-accounts` | Create login for a teacher profile; one per profile | ADMIN | CreateTeacherAccountRequest {teacherId, password} | UserAccountResponse |
| POST | `/api/users/student-accounts` | Create login for a student profile; one per profile | ADMIN | CreateStudentAccountRequest {studentId, password} | UserAccountResponse |
| POST | `/api/users/guardian-accounts` | Create PARENT login for a guardian; one per profile | ADMIN | CreateGuardianAccountRequest {guardianId, password} | UserAccountResponse |
| PATCH | `/api/users/me/password` | Change own password; current password required; signs out everywhere | Any signed-in | ChangePasswordRequest {currentPassword, newPassword} | Empty body |

### Students

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/students` | Create student | ADMIN | StudentRequest {firstName, lastName, email, dateOfBirth?, phoneNumber?, classRoomId?, admissionDate?} | StudentResponse |
| GET | `/api/students/me` | Student dashboard | STUDENT | — | StudentMeResponse |
| GET | `/api/students/me/report-card` | Own report card for a term | STUDENT | termId | PDF file |
| PATCH | `/api/students/me` | Update own phone number | STUDENT | UpdateOwnPhoneNumberRequest {phoneNumber?} | StudentResponse |
| GET | `/api/students/{id}` | View student; self, linked children, or the teacher's own students | Any signed-in | — | StudentResponse |
| GET | `/api/students/{id}/report-card` | Report card; teachers only as homeroom teacher | ADMIN, TEACHER, PARENT | termId | PDF file |
| GET | `/api/students` | Student directory (status defaults to ACTIVE); teachers see their own students | ADMIN, TEACHER | status?; page?; size? | Page<StudentResponse> |
| PUT | `/api/students/{id}` | Replace student | ADMIN | StudentRequest {firstName, lastName, email, dateOfBirth?, phoneNumber?, classRoomId?, admissionDate?} | StudentResponse |
| DELETE | `/api/students/{id}` | Delete student (hard delete) | ADMIN | — | Empty body |

### Teachers

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/teachers` | Create teacher | ADMIN | TeacherRequest {firstName, lastName, email, phoneNumber?} | TeacherResponse |
| GET | `/api/teachers/me` | Teacher dashboard | TEACHER | — | TeacherMeResponse |
| PATCH | `/api/teachers/me` | Update own phone number | TEACHER | UpdateOwnPhoneNumberRequest {phoneNumber?} | TeacherResponse |
| GET | `/api/teachers/{id}` | View one teacher | Any signed-in | — | TeacherResponse |
| GET | `/api/teachers` | List teachers | Any signed-in | page?; size? | Page<TeacherResponse> |
| PUT | `/api/teachers/{id}` | Replace teacher | ADMIN | TeacherRequest {firstName, lastName, email, phoneNumber?} | TeacherResponse |
| DELETE | `/api/teachers/{id}` | Delete teacher (hard delete) | ADMIN | — | Empty body |
| PUT | `/api/teachers/{id}/subjects` | Replace subject assignments | ADMIN | AssignSubjectsRequest {subjectIds} | TeacherResponse |

### Guardians and parents

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/guardians` | Create guardian | ADMIN | GuardianRequest {firstName, lastName, email, phoneNumber?} | GuardianResponse |
| GET | `/api/guardians/{id}` | View one guardian | ADMIN, TEACHER | — | GuardianResponse |
| GET | `/api/guardians` | List guardians | ADMIN, TEACHER | page?; size? | Page<GuardianResponse> |
| PUT | `/api/guardians/{id}` | Replace guardian | ADMIN | GuardianRequest {firstName, lastName, email, phoneNumber?} | GuardianResponse |
| DELETE | `/api/guardians/{id}` | Delete guardian (hard delete) | ADMIN | — | Empty body |
| PUT | `/api/guardians/{id}/students` | Replace linked students | ADMIN | AssignStudentsRequest {studentIds} | GuardianResponse |
| GET | `/api/parents/me` | Summary of each linked child | PARENT | — | ParentMeResponse |

### Classrooms

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/classrooms` | Create classroom | ADMIN | ClassRoomRequest {name, gradeLevel, capacity, teacherId?} | ClassRoomResponse |
| GET | `/api/classrooms/{id}` | View one classroom | Any signed-in | — | ClassRoomResponse |
| GET | `/api/classrooms` | List classrooms | Any signed-in | page?; size? | Page<ClassRoomResponse> |
| PUT | `/api/classrooms/{id}` | Replace classroom | ADMIN | ClassRoomRequest {name, gradeLevel, capacity, teacherId?} | ClassRoomResponse |
| DELETE | `/api/classrooms/{id}` | Delete classroom (hard delete) | ADMIN | — | Empty body |

### Subjects

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/subjects` | Create subject | ADMIN | SubjectRequest {name, code, credits?} | SubjectResponse |
| GET | `/api/subjects/available` | Subjects not yet enrolled this term | STUDENT | — | SubjectResponse[] |
| GET | `/api/subjects/{id}` | View one subject | Any signed-in | — | SubjectResponse |
| GET | `/api/subjects` | List subjects | Any signed-in | page?; size? | Page<SubjectResponse> |
| PUT | `/api/subjects/{id}` | Replace subject | ADMIN | SubjectRequest {name, code, credits?} | SubjectResponse |
| DELETE | `/api/subjects/{id}` | Delete subject (hard delete) | ADMIN | — | Empty body |

### Academic terms

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/terms` | Create term | ADMIN | TermRequest {name, startDate, endDate} | TermResponse |
| GET | `/api/terms/current` | Current term | Any signed-in | — | TermResponse |
| GET | `/api/terms/{id}` | View one term | Any signed-in | — | TermResponse |
| GET | `/api/terms` | List terms (unpaged) | Any signed-in | — | TermResponse[] |
| PUT | `/api/terms/{id}` | Replace term | ADMIN | TermRequest {name, startDate, endDate} | TermResponse |
| DELETE | `/api/terms/{id}` | Delete term (hard delete) | ADMIN | — | Empty body |
| PATCH | `/api/terms/{id}/activate` | Make this the only current term | ADMIN | — | TermResponse |
| PATCH | `/api/terms/{id}/open-registration` | Open self-enrollment | ADMIN | — | TermResponse |
| PATCH | `/api/terms/{id}/close-registration` | Close self-enrollment | ADMIN | — | TermResponse |

### Enrollment

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/enrollments` | Enroll an ACTIVE student; unique per student, subject, term | ADMIN | EnrollmentRequest {studentId, subjectId, termId, enrolledDate, status} | EnrollmentResponse |
| POST | `/api/enrollments/self` | Self-enroll in current term while registration open | STUDENT | SelfEnrollmentRequest {subjectId} | EnrollmentResponse |
| GET | `/api/enrollments/{id}` | View one enrollment | Any signed-in | — | EnrollmentResponse |
| GET | `/api/enrollments` | List; students and parents see own records only | Any signed-in | page?; size? | Page<EnrollmentResponse> |
| PUT | `/api/enrollments/{id}` | Replace enrollment | ADMIN | EnrollmentRequest {studentId, subjectId, termId, enrolledDate, status} | EnrollmentResponse |
| DELETE | `/api/enrollments/{id}` | Delete enrollment (hard delete) | ADMIN | — | Empty body |

### Academic years

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/academic-years` | Create an academic year | ADMIN | AcademicYearRequest {name, startDate, endDate} | AcademicYearResponse |
| GET | `/api/academic-years` | List academic years with their terms | Any signed-in | — | AcademicYearResponse[] |
| GET | `/api/academic-years/{id}` | View one academic year | Any signed-in | — | AcademicYearResponse |
| PUT | `/api/academic-years/{id}` | Rename or re-date a year that is not closed | ADMIN | AcademicYearRequest {name, startDate, endDate} | AcademicYearResponse |
| DELETE | `/api/academic-years/{id}` | Delete a planned year that has no terms | ADMIN | — | Empty body |
| PUT | `/api/academic-years/{id}/terms/{termId}` | Put a term into the year; its dates must fit inside it | ADMIN | — | AcademicYearResponse |
| PATCH | `/api/academic-years/{id}/activate` | Make this the active year; only one year is active | ADMIN | — | AcademicYearResponse |
| GET | `/api/academic-years/{id}/closure-check` | Preview closing: blockers and affected enrollments | ADMIN | — | ClosureCheckResponse |
| PATCH | `/api/academic-years/{id}/close` | Close the year; its records become read-only. Cannot be undone | ADMIN | — | AcademicYearResponse |

### Admissions

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/admissions` | Record an application for admission | ADMIN | AdmissionRequest {academicYearId?, firstName, lastName, email, dateOfBirth?, phoneNumber?, desiredGradeLevel, guardianName, guardianRelationship, guardianPhoneNumber, notes?} | AdmissionResponse |
| GET | `/api/admissions` | List applications, optionally by status | ADMIN | status?; page?; size? | Page<AdmissionResponse> |
| GET | `/api/admissions/{id}` | View one application | ADMIN | — | AdmissionResponse |
| PATCH | `/api/admissions/{id}/review` | SUBMITTED to UNDER_REVIEW | ADMIN | — | AdmissionResponse |
| PATCH | `/api/admissions/{id}/accept` | Accept an undecided application | ADMIN | DecisionRequest {note?} | AdmissionResponse |
| PATCH | `/api/admissions/{id}/reject` | Reject an undecided application | ADMIN | DecisionRequest {note?} | AdmissionResponse |
| PATCH | `/api/admissions/{id}/withdraw` | The applicant gave up their place | ADMIN | DecisionRequest {note?} | AdmissionResponse |
| POST | `/api/admissions/{id}/enroll` | Create the student record from an accepted application | ADMIN | EnrollApplicantRequest {classRoomId?, admissionDate?} | AdmissionResponse |

### Student lifecycle

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/students/{id}/withdraw` | Withdraw a student: leaves the class, drops active enrollments, disables sign-in | ADMIN | WithdrawRequest {effectiveDate?, reason} | StudentHistoryResponse |
| POST | `/api/students/{id}/reactivate` | Bring a withdrawn student back and restore sign-in | ADMIN | ReactivateRequest {effectiveDate?, reason, classRoomId?} | StudentHistoryResponse |
| POST | `/api/students/{id}/transfer` | Move a student to another classroom and record why | ADMIN | TransferRequest {classRoomId, effectiveDate?, reason} | StudentHistoryResponse |
| GET | `/api/students/{id}/history` | Status, classroom and enrollment history of a student | Any signed-in | — | StudentHistoryResponse |
| GET | `/api/classrooms/{id}/homeroom-history` | Who has been homeroom teacher of a classroom | ADMIN, TEACHER | — | HomeroomHistoryEntry[] |

### Emergency contacts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/students/{studentId}/emergency-contacts` | Emergency contacts of a student, most urgent first | Any signed-in | — | EmergencyContactResponse[] |
| POST | `/api/students/{studentId}/emergency-contacts` | Add an emergency contact | ADMIN | EmergencyContactRequest {name, relationship, phoneNumber, alternatePhoneNumber?, priority?, notes?} | EmergencyContactResponse |
| PUT | `/api/students/{studentId}/emergency-contacts/{contactId}` | Change an emergency contact | ADMIN | EmergencyContactRequest {name, relationship, phoneNumber, alternatePhoneNumber?, priority?, notes?} | EmergencyContactResponse |
| DELETE | `/api/students/{studentId}/emergency-contacts/{contactId}` | Remove an emergency contact | ADMIN | — | Empty body |

### Lesson changes and schedule

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/schedule` | Dated lessons for up to 31 days, limited to what the caller may see | Any signed-in | from; to; classRoomId?; teacherId? | LessonResponse[] |
| POST | `/api/schedule/changes` | Cancel, move or find a substitute for one lesson on one date | ADMIN | LessonChangeRequest {timetableId, lessonDate, type, reason, newDate?, startTime?, endTime?, room?, substituteTeacherId?} | LessonResponse |
| DELETE | `/api/schedule/changes/{id}` | Undo a change to a lesson that has not happened yet | ADMIN | — | Empty body |
| GET | `/api/schedule/changes/{id}/roster` | Students of a changed lesson, for the teacher who holds it | ADMIN, TEACHER | — | RosterEntry[] |
| GET | `/api/schedule/slots/{timetableId}/roster` | Class list of a weekly slot on a date, with attendance | ADMIN, TEACHER | date | SlotRosterEntry[] |

### Rooms

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/rooms` | Rooms and how many people each holds | Any signed-in | — | RoomResponse[] |
| POST | `/api/rooms` | Add a room | ADMIN | RoomRequest {name, capacity} | RoomResponse |
| PUT | `/api/rooms/{id}` | Rename a room or change its capacity | ADMIN | RoomRequest {name, capacity} | RoomResponse |
| DELETE | `/api/rooms/{id}` | Delete a room that no exam uses | ADMIN | — | Empty body |

### Exam sessions

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/exam-sessions` | Exam timetable, optionally for one exam period | Any signed-in | examPeriodId? | ExamSessionResponse[] |
| POST | `/api/exam-sessions` | Book a class's exam into a room at a time | ADMIN | ExamSessionRequest {examPeriodId, subjectId, classRoomId, roomId, invigilatorId?, examDate, startTime, endTime} | ExamSessionResponse |
| PUT | `/api/exam-sessions/{id}` | Change an exam session | ADMIN | ExamSessionRequest {examPeriodId, subjectId, classRoomId, roomId, invigilatorId?, examDate, startTime, endTime} | ExamSessionResponse |
| DELETE | `/api/exam-sessions/{id}` | Remove an exam session | ADMIN | — | Empty body |

### Timetables

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/timetables` | Create slot; teacher qualified; no teacher, classroom or room overlap within the same dates | ADMIN | TimetableRequest {title, dayOfWeek, startTime, endTime, room?, classRoomId?, subjectId?, teacherId?, validFrom?, validTo?} | TimetableResponse |
| GET | `/api/timetables/{id}` | View one timetable slot | Any signed-in | — | TimetableResponse |
| GET | `/api/timetables` | List timetable slots | Any signed-in | page?; size? | Page<TimetableResponse> |
| GET | `/api/timetables/teacher/{teacherId}` | Weekly slots for a teacher; ended ones only on request | Any signed-in | includeEnded? | TimetableResponse[] |
| GET | `/api/timetables/classroom/{classRoomId}` | Weekly slots for a classroom; ended ones only on request | Any signed-in | includeEnded? | TimetableResponse[] |
| PUT | `/api/timetables/{id}` | Replace slot; omitted dates are kept; ended slots refused | ADMIN | TimetableRequest {…, validFrom?, validTo?} | TimetableResponse |
| DELETE | `/api/timetables/{id}` | Delete timetable slot (hard delete) | ADMIN | — | Empty body |
| PATCH | `/api/timetables/{id}/end` | Set the last date and keep the slot as history | ADMIN | EndTimetableRequest {lastDate} | TimetableResponse |

### Holidays

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/holidays` | Create holiday | ADMIN | HolidayRequest {name, startDate, endDate, description?} | HolidayResponse |
| GET | `/api/holidays/{id}` | View one holiday | Any signed-in | — | HolidayResponse |
| GET | `/api/holidays` | List holidays (unpaged) | Any signed-in | — | HolidayResponse[] |
| PUT | `/api/holidays/{id}` | Replace holiday | ADMIN | HolidayRequest {name, startDate, endDate, description?} | HolidayResponse |
| DELETE | `/api/holidays/{id}` | Delete holiday (hard delete) | ADMIN | — | Empty body |

### Exam periods

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/exam-periods` | Create; dates must fall inside term | ADMIN | ExamPeriodRequest {termId, examType, name, startDate, endDate} | ExamPeriodResponse |
| GET | `/api/exam-periods/{id}` | View one exam period | Any signed-in | — | ExamPeriodResponse |
| GET | `/api/exam-periods` | List exam periods, optionally by term (unpaged) | Any signed-in | termId? | ExamPeriodResponse[] |
| PUT | `/api/exam-periods/{id}` | Replace exam period | ADMIN | ExamPeriodRequest {termId, examType, name, startDate, endDate} | ExamPeriodResponse |
| DELETE | `/api/exam-periods/{id}` | Delete exam period (hard delete) | ADMIN | — | Empty body |

### Subject attendance

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/attendances` | Record one; assigned class only; not future, holiday or out of term | ADMIN, TEACHER | AttendanceRequest {enrollmentId, attendanceDate, status} | AttendanceResponse |
| POST | `/api/attendances/bulk` | Record many for one subject and date | ADMIN, TEACHER | BulkAttendanceRequest {attendanceDate, entries} | AttendanceResponse[] |
| GET | `/api/attendances/{id}` | View one attendance record | Any signed-in | — | AttendanceResponse |
| GET | `/api/attendances` | List; students and parents scoped | Any signed-in | page?; size? | Page<AttendanceResponse> |
| PUT | `/api/attendances/{id}` | Replace attendance record | ADMIN, TEACHER | AttendanceRequest {enrollmentId, attendanceDate, status} | AttendanceResponse |
| DELETE | `/api/attendances/{id}` | Delete attendance record (hard delete) | ADMIN | — | Empty body |
| GET | `/api/attendances/{id}/history` | Every change made to a record | ADMIN, TEACHER | — | AttendanceHistoryResponse[] |

### Attendance rules and alerts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/attendance-policy` | Alert thresholds and correction rules | ADMIN, TEACHER | — | AttendancePolicyResponse |
| PUT | `/api/attendance-policy` | Replace the attendance rules | ADMIN | AttendancePolicyRequest {notifyOnAbsence, absenceThreshold?, lateThreshold?, teacherEditWindowDays?} | AttendancePolicyResponse |

### Attendance corrections

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/attendance-corrections` | Ask for an attendance record to be corrected | Any signed-in | CorrectionRequest {attendanceId, requestedStatus, reason} | CorrectionResponse |
| GET | `/api/attendance-corrections` | Correction requests the caller may see | Any signed-in | status?; page?; size? | Page<CorrectionResponse> |
| GET | `/api/attendance-corrections/{id}` | One correction request | Any signed-in | — | CorrectionResponse |
| PATCH | `/api/attendance-corrections/{id}/approve` | Approve and apply a correction | ADMIN, TEACHER | CorrectionDecisionRequest {note?} | CorrectionResponse |
| PATCH | `/api/attendance-corrections/{id}/reject` | Reject a correction | ADMIN, TEACHER | CorrectionDecisionRequest {note?} | CorrectionResponse |
| PATCH | `/api/attendance-corrections/{id}/cancel` | Withdraw your own request | Any signed-in | — | CorrectionResponse |

### Attendance summaries and reports

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/students/{studentId}/attendance/summary` | A student's attendance totals, overall and by subject | Any signed-in | from?; to? | StudentAttendanceSummary |
| GET | `/api/students/{studentId}/attendance/calendar` | A month of a student's attendance and holidays | Any signed-in | month | AttendanceCalendar |
| GET | `/api/attendance-reports/at-risk` | Students at or over an absence or lateness threshold in a term | ADMIN, TEACHER | termId | AtRiskStudent[] |
| GET | `/api/attendance-reports/export` | A classroom's attendance as a CSV file | ADMIN, TEACHER | classRoomId; from; to | CSV file |

### Leave requests

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/leave-requests` | Request leave; start today or later | STUDENT, TEACHER | LeaveRequestRequest {startDate, endDate, reason} | LeaveRequestResponse |
| GET | `/api/leave-requests/me` | Own requests | STUDENT, TEACHER | page?; size? | Page<LeaveRequestResponse> |
| GET | `/api/leave-requests` | Review queue; teachers see homeroom students | ADMIN, TEACHER | status?; page?; size? | Page<LeaveRequestResponse> |
| PATCH | `/api/leave-requests/{id}/cancel` | Cancel own pending request | STUDENT, TEACHER | — | Empty body |
| PATCH | `/api/leave-requests/{id}/approve` | Approve; teacher must be homeroom teacher | ADMIN, TEACHER | LeaveRequestDecisionRequest {note?} | LeaveRequestResponse |
| PATCH | `/api/leave-requests/{id}/reject` | Reject; teacher must be homeroom teacher | ADMIN, TEACHER | LeaveRequestDecisionRequest {note?} | LeaveRequestResponse |

### Absence excuses

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/absence-excuses` | Excuse a linked child, dates up to today | PARENT | AbsenceExcuseRequest {studentId, startDate, endDate, reason} | AbsenceExcuseResponse |
| GET | `/api/absence-excuses/me` | Own excuses | PARENT | page?; size? | Page<AbsenceExcuseResponse> |
| GET | `/api/absence-excuses` | Review queue; teachers see homeroom students | ADMIN, TEACHER | status?; page?; size? | Page<AbsenceExcuseResponse> |
| PATCH | `/api/absence-excuses/{id}/approve` | Approve; ABSENT rows in range become EXCUSED | ADMIN, TEACHER | AbsenceExcuseDecisionRequest {note?} | AbsenceExcuseResponse |
| PATCH | `/api/absence-excuses/{id}/reject` | Reject | ADMIN, TEACHER | AbsenceExcuseDecisionRequest {note?} | AbsenceExcuseResponse |

### Check-in and check-out

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/check-ins/check-in` | Open on-site session; allowed networks only | STUDENT, TEACHER | — | CheckInResponse |
| POST | `/api/check-ins/check-out` | Close open session; allowed networks only | STUDENT, TEACHER | — | CheckInResponse |
| GET | `/api/check-ins/me` | Own sessions | STUDENT, TEACHER | page?; size? | Page<CheckInResponse> |
| GET | `/api/check-ins` | All sessions | ADMIN | page?; size? | Page<CheckInResponse> |

### Grades

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/grades` | Enter score 0-100; assigned class only; one per exam type and date; `draft` hides it until published | ADMIN, TEACHER | GradeRequest {enrollmentId, examType, score, examDate, draft?, reason?} | GradeResponse |
| POST | `/api/grades/bulk` | Bulk entry for one subject, exam type and date; all or nothing | ADMIN, TEACHER | BulkGradeRequest {examType, examDate, draft?, entries} | GradeResponse[] |
| GET | `/api/grades/{id}` | View; unpublished grades do not exist for students and parents | Any signed-in | — | GradeResponse |
| GET | `/api/grades` | List, optional status filter; families receive published grades only | Any signed-in | status?; page?; size? | Page<GradeResponse> |
| PUT | `/api/grades/{id}` | Update; a published grade needs `reason`; locked grades are refused | ADMIN, TEACHER | GradeRequest {enrollmentId, examType, score, examDate, draft?, reason?} | GradeResponse |
| DELETE | `/api/grades/{id}` | Delete an unpublished grade; history is kept | ADMIN | — | Empty body |
| POST | `/api/grades/submit` | Send draft grades for review | ADMIN, TEACHER | GradeIdsRequest {gradeIds, reason?} | GradeResponse[] |
| POST | `/api/grades/publish` | Make draft or submitted grades visible to students and parents | ADMIN | GradeIdsRequest {gradeIds, reason?} | GradeResponse[] |
| POST | `/api/grades/return` | Return submitted or published grades to draft, with a reason | ADMIN | GradeIdsRequest {gradeIds, reason?} | GradeResponse[] |
| POST | `/api/grades/lock` | Make published grades final | ADMIN | GradeIdsRequest {gradeIds, reason?} | GradeResponse[] |
| POST | `/api/grades/unlock` | Reopen locked grades, with a reason | ADMIN | GradeIdsRequest {gradeIds, reason?} | GradeResponse[] |
| GET | `/api/grades/{id}/history` | Every change made to a grade | ADMIN, TEACHER | — | GradeHistoryResponse[] |

### Grade appeals

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/grade-appeals` | 201. Appeal your own published grade | STUDENT | GradeAppealRequest {gradeId, reason} | GradeAppealResponse |
| GET | `/api/grade-appeals` | List what the caller may see | Any signed-in | status?; page?; size? | Page<GradeAppealResponse> |
| PATCH | `/api/grade-appeals/{id}/accept` | Agree a correction is needed; changes nothing | ADMIN, TEACHER | GradeAppealDecisionRequest {note} | GradeAppealResponse |
| PATCH | `/api/grade-appeals/{id}/reject` | Refuse with a reason | ADMIN, TEACHER | GradeAppealDecisionRequest {note} | GradeAppealResponse |
| PATCH | `/api/grade-appeals/{id}/withdraw` | Withdraw your pending appeal | STUDENT | — | GradeAppealResponse |

### Grading setup

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/grading-scales` | The default grading scale and any per-year scales | Any signed-in | — | GradingScaleResponse[] |
| PUT | `/api/grading-scales/default` | Replace the default scale; published grades keep their letters | ADMIN | GradingScaleRequest {name, bands} | GradingScaleResponse |
| PUT | `/api/grading-scales/academic-years/{academicYearId}` | Give an academic year its own scale | ADMIN | GradingScaleRequest {name, bands} | GradingScaleResponse |
| DELETE | `/api/grading-scales/academic-years/{academicYearId}` | Return an academic year to the default scale | ADMIN | — | Empty body |
| GET | `/api/terms/{termId}/assessment-weights` | How exam types are weighted in a term | Any signed-in | — | AssessmentWeightsResponse[] |
| PUT | `/api/terms/{termId}/assessment-weights` | Set the weights of a term, or of one subject in it; they must total 100 | ADMIN | AssessmentWeightsRequest {subjectId?, weights} | AssessmentWeightsResponse |
| DELETE | `/api/terms/{termId}/assessment-weights` | Remove weights, so a plain average is used | ADMIN | subjectId? | Empty body |

### Transcripts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/students/me/transcript` | My results across every term, with GPA | Any signed-in | — | TranscriptResponse |
| GET | `/api/students/me/transcript/pdf` | My transcript as a PDF | Any signed-in | — | PDF file |
| GET | `/api/students/{id}/transcript` | A student's results across every term, with GPA | Any signed-in | — | TranscriptResponse |
| GET | `/api/students/{id}/transcript/pdf` | A student's transcript as a PDF | Any signed-in | — | PDF file |

### Assignments and submissions

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/assignments` | Create assignment | ADMIN, TEACHER | AssignmentRequest {subjectId, teacherId, title, description?, dueDate, draft?, maxScore?} | AssignmentResponse |
| GET | `/api/assignments/{id}` | View an assignment the caller is allowed to see | Any signed-in | — | AssignmentResponse |
| GET | `/api/assignments` | List; students by active enrollment, teachers by subject | Any signed-in | page?; size? | Page<AssignmentResponse> |
| PUT | `/api/assignments/{id}` | Replace assignment | ADMIN, TEACHER | AssignmentRequest {subjectId, teacherId, title, description?, dueDate, draft?, maxScore?} | AssignmentResponse |
| PATCH | `/api/assignments/{id}/publish` | Publish a draft | ADMIN, TEACHER | — | AssignmentResponse |
| DELETE | `/api/assignments/{id}` | Delete assignment (hard delete) | ADMIN | — | Empty body |
| GET | `/api/assignments/{assignmentId}/attachments` | Files attached to the assignment | Any signed-in | — | AttachmentResponse[] |
| POST | `/api/assignments/{assignmentId}/attachments` | Attach a file to the assignment | ADMIN, TEACHER | object {file} | AttachmentResponse |
| GET | `/api/assignments/{assignmentId}/attachments/{attachmentId}` | Download an assignment file | Any signed-in | — | byte |
| DELETE | `/api/assignments/{assignmentId}/attachments/{attachmentId}` | Remove an assignment file | ADMIN, TEACHER | — | Empty body |
| POST | `/api/assignments/{assignmentId}/submissions/{submissionId}/attachments` | Attach a file to your submission | STUDENT | object {file} | AttachmentResponse |
| GET | `/api/assignments/{assignmentId}/submissions/{submissionId}/attachments/{attachmentId}` | Download a submission file | Any signed-in | — | byte |
| DELETE | `/api/assignments/{assignmentId}/submissions/{submissionId}/attachments/{attachmentId}` | Remove a file from your submission | STUDENT | — | Empty body |
| POST | `/api/assignments/{assignmentId}/submissions` | Submit text once; marked ON_TIME or LATE | STUDENT | SubmissionRequest {content} | SubmissionResponse |
| GET | `/api/assignments/{assignmentId}/submissions` | List submissions; teacher must teach subject (unpaged) | ADMIN, TEACHER | — | SubmissionResponse[] |
| GET | `/api/assignments/{assignmentId}/submissions/mine` | Your own submission for an assignment | STUDENT | — | SubmissionDetailResponse |
| GET | `/api/assignments/{assignmentId}/submissions/{submissionId}` | One submission with earlier attempts and files | Any signed-in | — | SubmissionDetailResponse |
| GET | `/api/students/{studentId}/submissions` | A student's submissions, newest first | ADMIN, STUDENT, PARENT | page?; size? | Page<SubmissionResponse> |
| PUT | `/api/assignments/{assignmentId}/submissions/{submissionId}/review` | Give feedback and a score | ADMIN, TEACHER | ReviewRequest {score?, feedback?} | SubmissionResponse |
| PATCH | `/api/assignments/{assignmentId}/submissions/{submissionId}/return` | Ask for another attempt | ADMIN, TEACHER | ReturnRequest {feedback, resubmitBy?} | SubmissionResponse |
| POST | `/api/assignments/{id}/gradebook` | Create or update draft grades from marked submissions (author or admin) | ADMIN, TEACHER | GradebookRequest? {examType?, examDate?} | GradebookResponse |
| GET | `/api/assignments/{assignmentId}/missing` | Students who have not handed in (unpaged) | ADMIN, TEACHER | — | MissingSubmissionResponse[] |
| GET | `/api/students/{studentId}/assignments` | A student's assignments with progress state | ADMIN, STUDENT, PARENT | page?; size? | Page<StudentAssignmentResponse> |

### Reports and report cards

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/reports/class-performance` | Average score and count per subject; teachers only for their homeroom class | ADMIN, TEACHER | classroomId | ClassPerformanceResponse |
| GET | `/api/reports/attendance-summary` | Attendance counts and rate per classroom (only PRESENT counts) | ADMIN | from; to | AttendanceSummaryResponse |

### Announcements

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/announcements` | Publish; teachers only to own homeroom class | ADMIN, TEACHER | AnnouncementRequest {title, body, audience, classRoomId?, pinned?} | AnnouncementResponse |
| GET | `/api/announcements/me` | Personal feed, pinned then newest | Any signed-in | page?; size? | Page<AnnouncementResponse> |
| GET | `/api/announcements` | List announcements | ADMIN | page?; size? | Page<AnnouncementResponse> |
| GET | `/api/announcements/{id}` | View if visible to caller, else 404 | Any signed-in | — | AnnouncementResponse |
| PUT | `/api/announcements/{id}` | Edit; teachers own posts only | ADMIN, TEACHER | AnnouncementRequest {title, body, audience, classRoomId?, pinned?} | AnnouncementResponse |
| DELETE | `/api/announcements/{id}` | Delete; teachers own posts only | ADMIN, TEACHER | — | Empty body |

### Parent–teacher messaging

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/conversations` | Start parent–teacher thread about a student | PARENT, TEACHER | StartConversationRequest {studentId, teacherId?, guardianId?, subject, body} | ConversationResponse |
| GET | `/api/conversations` | Inbox with unread counts; admin sees all | ADMIN, PARENT, TEACHER | page?; size? | Page<ConversationResponse> |
| GET | `/api/conversations/contacts` | Teachers a parent may contact | PARENT | studentId | TeacherSummary[] |
| GET | `/api/conversations/{id}/messages` | Messages; participants or admin | ADMIN, PARENT, TEACHER | page?; size? | Page<MessageResponse> |
| POST | `/api/conversations/{id}/messages` | Reply; participants only | PARENT, TEACHER | SendMessageRequest {body} | MessageResponse |
| PATCH | `/api/conversations/{id}/read` | Mark read; participants only | PARENT, TEACHER | — | Empty body |

### Year-end rollover

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/rollover/preview` | Show promotion, graduation and capacity effects | ADMIN | RolloverRequest {mappings, graduatingClassRoomIds, heldBackStudentIds} | RolloverResponse |
| POST | `/api/rollover/execute` | Apply the plan once per cycle in one transaction; rejects capacity problems | ADMIN | RolloverRequest {mappings, graduatingClassRoomIds, heldBackStudentIds} | RolloverResponse |

### Fee structures

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/fee-structures` | Create fee structure | ADMIN | FeeStructureRequest {gradeLevel, termId, description, amount} | FeeStructureResponse |
| GET | `/api/fee-structures/{id}` | View one fee structure | ADMIN | — | FeeStructureResponse |
| GET | `/api/fee-structures` | List fee structures | ADMIN | page?; size? | Page<FeeStructureResponse> |
| PUT | `/api/fee-structures/{id}` | Replace fee structure | ADMIN | FeeStructureRequest {gradeLevel, termId, description, amount} | FeeStructureResponse |
| DELETE | `/api/fee-structures/{id}` | Delete fee structure (hard delete) | ADMIN | — | Empty body |

### Invoices and payments

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/invoices` | Create invoice | ADMIN | InvoiceRequest {studentId, description, amount, dueDate} | InvoiceResponse |
| GET | `/api/invoices/{id}` | View with balance; owner, linked parent or admin | ADMIN, STUDENT, PARENT | — | InvoiceResponse |
| GET | `/api/invoices` | List; students and parents see their own; teachers have no access | ADMIN, STUDENT, PARENT | page?; size? | Page<InvoiceResponse> |
| PUT | `/api/invoices/{id}` | Update; student and amount are frozen once money is recorded | ADMIN | InvoiceRequest {studentId, description, amount, dueDate} | InvoiceResponse |
| PATCH | `/api/invoices/{id}/cancel` | Cancel an invoice | ADMIN | CancelInvoiceRequest {reason} | InvoiceResponse |
| POST | `/api/invoices/{id}/adjustments` | Add a charge, discount, scholarship or credit | ADMIN | header Idempotency-Key?; AdjustmentRequest {type, amount, reason, idempotencyKey?} | AdjustmentResponse |
| GET | `/api/invoices/{id}/adjustments` | Adjustment history; owner, linked parent or admin | ADMIN, STUDENT, PARENT | — | AdjustmentResponse[] |
| DELETE | `/api/invoices/{id}` | Delete only if there is no payment or adjustment history | ADMIN | — | Empty body |
| POST | `/api/invoices/{invoiceId}/payments` | Record a payment; locked against overpayment; Idempotency-Key supported | ADMIN | header Idempotency-Key?; PaymentRequest {amount, paidDate, method, reference?, idempotencyKey?} | PaymentResponse |
| POST | `/api/invoices/{invoiceId}/payments/{paymentId}/reverse` | Reverse a payment recorded by mistake | ADMIN | header Idempotency-Key?; ReversalRequest {amount?, reason, idempotencyKey?} | PaymentResponse |
| GET | `/api/invoices/{invoiceId}/payments` | Payment and reversal history; owner, linked parent or admin | ADMIN, STUDENT, PARENT | — | PaymentResponse[] |

### Scholarships and discounts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/scholarships` | Create a scholarship or discount | ADMIN | ScholarshipRequest {name, type, mode, value, active?} | ScholarshipResponse |
| PUT | `/api/scholarships/{id}` | Change or retire a scholarship | ADMIN | ScholarshipRequest {name, type, mode, value, active?} | ScholarshipResponse |
| GET | `/api/scholarships` | All scholarships and discounts | ADMIN | — | ScholarshipResponse[] |
| POST | `/api/students/{studentId}/scholarships` | Award a scholarship to a student | ADMIN | AwardRequest {scholarshipId, validFrom, validTo?} | AwardResponse |
| GET | `/api/students/{studentId}/scholarships` | A student's awards | ADMIN, STUDENT, PARENT | — | AwardResponse[] |
| PATCH | `/api/students/{studentId}/scholarships/{awardId}/revoke` | Revoke an award | ADMIN | RevokeRequest {reason} | AwardResponse |
| POST | `/api/invoices/{invoiceId}/apply-scholarships` | Apply the student's awards to an existing invoice | ADMIN | — | AdjustmentResponse[] |

### Installment plans

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/invoices/{invoiceId}/installments` | An invoice's installment plan and what is paid on each part | ADMIN, STUDENT, PARENT | — | InstallmentPlanResponse |
| PUT | `/api/invoices/{invoiceId}/installments` | Set or replace the installment plan | ADMIN | InstallmentPlanRequest {installments} | InstallmentPlanResponse |
| DELETE | `/api/invoices/{invoiceId}/installments` | Remove the installment plan | ADMIN | — | Empty body |

### Receipts, statements, reports and reminders

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/finance/outstanding` | Unpaid balances by student and by how late they are | ADMIN | page?; size? | OutstandingReport |
| GET | `/api/finance/outstanding/export` | Unpaid balances as a CSV file | ADMIN | — | CSV file |
| GET | `/api/finance/collections` | Money collected between two dates, by method and month | ADMIN | from; to | CollectionReport |
| GET | `/api/finance/collections/export` | Payments between two dates as a CSV file | ADMIN | from; to | CSV file |
| GET | `/api/finance/revenue` | Billed, reduced and collected amounts between two dates | ADMIN | from; to | RevenueReport |
| GET | `/api/finance/payments` | Look up payments by their external reference | ADMIN | reference | PaymentRecord[] |
| POST | `/api/finance/reminders/run` | Send due-date reminders now | ADMIN | — | ReminderResult |
| GET | `/api/invoices/{invoiceId}/payments/{paymentId}/receipt` | A receipt as a PDF file | ADMIN, STUDENT, PARENT | — | PDF file |
| GET | `/api/students/{studentId}/statement` | A student's account: charges, payments and running balance | ADMIN, STUDENT, PARENT | from?; to? | Statement |
| GET | `/api/students/{studentId}/statement/pdf` | The account statement as a PDF file | ADMIN, STUDENT, PARENT | from?; to? | PDF file |

### Audit log

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/audit-log` | Who changed what, newest first | ADMIN | actorUserId?; method?; route?; from?; to?; page?; size? | Page<AuditEntryResponse> |

### School settings

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/school-settings` | The school's name, contact details and currency | Any signed-in | — | SchoolSettingsResponse |
| PUT | `/api/school-settings` | Replace the school settings | ADMIN | SchoolSettingsRequest {schoolName, address?, phoneNumber?, email?, currency, documentFooter?} | SchoolSettingsResponse |

### Dashboards

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/admin/dashboard` | School-wide counts | ADMIN | — | AdminDashboardResponse |
| GET | `/api/dashboard` | What is waiting for you, and the next seven days | Any signed-in | — | OverviewResponse |

### Notifications and email

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/email-deliveries` | Queued, sent and failed email | ADMIN | status?; page?; size? | Page<EmailDeliveryResponse> |
| POST | `/api/email-deliveries/{id}/retry` | Try a failed email again | ADMIN | — | EmailDeliveryResponse |
| GET | `/api/notifications` | Own notifications, newest first | Any signed-in | page?; size? | Page<NotificationResponse> |
| GET | `/api/notifications/unread` | Your unread notifications, newest first | Any signed-in | page?; size? | Page<NotificationResponse> |
| GET | `/api/notifications/unread-count` | How many notifications you have not read | Any signed-in | — | UnreadCountResponse |
| PATCH | `/api/notifications/read-all` | Mark all your notifications as read | Any signed-in | — | MarkedReadResponse |
| PATCH | `/api/notifications/{id}/read` | Mark own notification read | Any signed-in | — | NotificationResponse |
| GET | `/api/notification-preferences` | Which notifications you receive | Any signed-in | — | PreferenceItem[] |
| PUT | `/api/notification-preferences` | Change which notifications you receive | Any signed-in | PreferencesRequest {preferences} | PreferenceItem[] |

### Calendar

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/calendar` | Holidays, exams, deadlines and optionally lessons, for up to 31 days | Any signed-in | from; to; types? | CalendarEvent[] |

### CSV import and export

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/exports/students` | Students as a CSV file | ADMIN | status?; classRoomId? | CSV file |
| GET | `/api/exports/teachers` | Teachers as a CSV file | ADMIN | — | CSV file |
| POST | `/api/imports/students` | Check or import students from a CSV file | ADMIN | dryRun?; object {file} | ImportResult |
| POST | `/api/imports/teachers` | Check or import teachers from a CSV file | ADMIN | dryRun?; object {file} | ImportResult |
| GET | `/api/imports/students/template` | Empty student CSV file with the expected column names | ADMIN | — | CSV file |
| GET | `/api/imports/teachers/template` | Empty teacher CSV file with the expected column names | ADMIN | — | CSV file |

### Health and metrics (Actuator)

| Method | Path | Purpose | Roles |
| --- | --- | --- | --- |
| GET | `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` | Status; details for ADMIN only | Public |
| GET | `/actuator/info`, `/actuator/metrics`, `/actuator/metrics/{name}` | Information and metrics | ADMIN |

These are not counted in the 283 API operations.

**API changes in Phase 7:** 11 new operations (password reset, slot end, slot roster, assignment progress, missing work, gradebook, five grade appeal routes). Changed: timetable requests and responses carry `validFrom`/`validTo`; slot lists hide ended slots; rollover accepts `academicYearId`; rejecting leave or an excuse without a note is now 400; class performance and report cards are open to more roles; `/api/dashboard` has more fields.

**API changes in the final phases:** no routes added or removed in the application API. Schedule responses can have status `REPLACED_BY_EXAM`; the new 409 cases are listed in section 8; OpenAPI now states roles, public endpoints, paging, downloads and standard error responses.

## 10. Database schema overview

| Table | Columns |
| --- | --- |
| `absence_excuses` | id, student_id, guardian_id, start_date, end_date, reason, status, reviewer_user_id, review_note, excused_attendance_count, created_at, decided_at |
| `academic_years` | id, name, start_date, end_date, status, closed_at, closed_by |
| `admission_applications` | id, academic_year_id, first_name, last_name, email, date_of_birth, phone_number, desired_grade_level, guardian_name, guardian_relationship, guardian_phone_number, notes, status, review_note, reviewed_by, decided_at, student_id, created_at |
| `announcements` | id, title, body, audience, class_room_id, author_user_id, author_role, pinned, created_at, updated_at |
| `assessment_weights` | id, term_id, subject_id, exam_type, weight |
| `assignment_grades` | id, submission_id, grade_id, source_score, synced_by, synced_at |
| `assignments` | id, subject_id, teacher_id, title, description, due_date, status, published_at, max_score |
| `attachments` | id, assignment_id, submission_id, attempt, original_name, content_type, size_bytes, storage_key, uploaded_by, uploaded_at |
| `attendance_alerts` | id, student_id, type, reference_key, created_at |
| `attendance_corrections` | id, attendance_id, enrollment_id, attendance_date, status_at_request, requested_status, reason, status, requested_by, requested_by_role, created_at, reviewed_by, review_note, decided_at |
| `attendance_history` | id, attendance_id, enrollment_id, action, old_date, new_date, old_status, new_status, reason, changed_by, changed_at |
| `attendance_policy` | id, notify_on_absence, absence_threshold, late_threshold, teacher_edit_window_days |
| `attendances` | id, enrollment_id, attendance_date, status, class_room_id |
| `audit_log` | id, occurred_at, actor_user_id, actor_role, method, route, path_parameters, status, client_address, request_id |
| `check_ins` | id, requester_role, student_id, teacher_id, check_in_time, check_in_ip_address, check_out_time, check_out_ip_address, legacy_duplicate |
| `class_room_memberships` | id, student_id, class_room_id, start_date, end_date, start_reason, end_reason, backfilled, recorded_by, recorded_at |
| `class_rooms` | id, name, grade_level, capacity, teacher_id |
| `conversations` | id, student_id, guardian_id, teacher_id, subject, created_at, last_message_at, guardian_last_read_at, teacher_last_read_at |
| `data_migration_notes` | id, migration, table_name, row_id, note, created_at |
| `email_outbox` | id, recipient, subject, body, status, attempts, next_attempt_at, last_error, created_at, sent_at |
| `emergency_contacts` | id, student_id, name, relationship, phone_number, alternate_phone_number, priority, notes |
| `enrollments` | id, student_id, subject_id, enrolled_date, status, term_id, subject_code, subject_name, credits, snapshot_backfilled |
| `exam_periods` | id, term_id, exam_type, name, start_date, end_date |
| `exam_sessions` | id, exam_period_id, subject_id, class_room_id, room_id, invigilator_id, exam_date, start_time, end_time |
| `fee_structures` | id, grade_level, term_id, description, amount |
| `grade_appeals` | id, grade_id, student_id, requested_by, reason, status, decision_note, decided_by, decided_at, created_at |
| `grade_bands` | id, grading_scale_id, letter, min_score, grade_point |
| `grade_history` | id, grade_id, enrollment_id, action, old_score, new_score, old_status, new_status, reason, changed_by, changed_at |
| `grades` | id, enrollment_id, exam_type, score, exam_date, legacy_duplicate, class_room_id, status, published_at, published_by, letter_grade, grade_point |
| `grading_scales` | id, academic_year_id, name |
| `guardian_students` | guardian_id, student_id |
| `guardians` | id, first_name, last_name, email, phone_number, user_id |
| `holidays` | id, name, start_date, end_date, description |
| `homeroom_assignments` | id, class_room_id, teacher_id, start_date, end_date, backfilled, recorded_by, recorded_at |
| `in_app_notifications` | id, recipient_id, type, message, read, created_at |
| `installments` | id, invoice_id, sequence, due_date, amount, created_by, created_at, superseded_at |
| `invoice_adjustments` | id, invoice_id, type, amount, reason, idempotency_key, created_by, created_at |
| `invoices` | id, student_id, description, amount, due_date, status, fee_structure_id, paid_amount, adjustment_amount, legacy_overpaid, legacy_duplicate, cancelled_at, cancelled_by, cancellation_reason, overdue_notified_at, created_at |
| `leave_requests` | id, requester_role, student_id, teacher_id, start_date, end_date, reason, status, reviewer_user_id, review_note, created_at, decided_at |
| `messages` | id, conversation_id, sender_role, sender_user_id, body, sent_at |
| `notification_preferences` | id, user_id, category, in_app, email |
| `payment_reminders` | id, invoice_id, due_date, kind, created_at |
| `payments` | id, invoice_id, amount, paid_date, method, kind, reversed_payment_id, reason, reference, idempotency_key, recorded_by, created_at |
| `rollover_records` | id, student_id, cycle, from_class_room_id, to_class_room_id, outcome, executed_by, executed_at |
| `rooms` | id, name, capacity |
| `scholarships` | id, name, type, mode, value, active |
| `school_settings` | id, school_name, address, phone_number, email, currency, document_footer |
| `student_scholarships` | id, student_id, scholarship_id, valid_from, valid_to, assigned_by, assigned_at, revoked_at, revoked_by, revoke_reason |
| `student_status_history` | id, student_id, from_status, to_status, effective_date, reason, changed_by, changed_at |
| `students` | id, first_name, last_name, email, date_of_birth, phone_number, class_room_id, user_id, status, student_number, admission_date |
| `subjects` | id, name, code, credits |
| `submission_attempts` | id, submission_id, attempt, content, submitted_at, status, score, feedback, reviewed_by, reviewed_at |
| `submissions` | id, assignment_id, student_id, content, submitted_at, status, review_state, attempt, score, feedback, reviewed_by, reviewed_at, resubmit_by |
| `teacher_subjects` | teacher_id, subject_id |
| `teachers` | id, first_name, last_name, email, phone_number, user_id |
| `terms` | id, name, start_date, end_date, is_current, registration_open, academic_year_id |
| `timetable_exceptions` | id, timetable_id, lesson_date, type, title, class_room_id, subject_id, original_teacher_id, original_start_time, original_end_time, new_date, start_time, end_time, room, teacher_id, reason, created_by, created_at |
| `timetables` | id, title, day_of_week, start_time, end_time, room, class_room_id, subject_id, teacher_id, conflict_exempt, valid_from, valid_to |
| `users` | id, email, password_hash, role, enabled, created_at, token_version, password_changed_at, suspended_at, suspended_by, suspension_reason |

Unique rules: user, teacher, student and guardian email; subject code; profile `user_id`; (student, subject, term) on enrollments; (enrollment, date) on attendance; (assignment, student) on submissions; one grade per (enrollment, exam type, date); one open check-in per person; one current term; one generated invoice per (student, fee structure); idempotency keys; (student, cycle) on rollover records; one pending correction per attendance record; one live award per student and scholarship; one reminder per invoice and due date. Exclusion constraints stop teacher, classroom and room double booking. `CHECK` constraints cover amounts, scores, date ranges and status values. Rows older than a rule are exempted through `legacy_*` or `conflict_exempt` flags. Diagram source: [schema.dbml](schema.dbml).

## 11. Flyway migration inventory

63 migrations. In the Phase 7 test run all applied to an empty PostgreSQL 16 database, and V47 onward applied on top of a V46 database holding deliberately bad rows (`MigrationUpgradeTest`). The developer upgraded an existing database from V46 to V60; V61–V63 have not been applied to it yet.

| Version | Change |
| --- | --- |
| V1 | create subjects |
| V2 | seed subjects |
| V3 | create teachers |
| V4 | seed teachers |
| V5 | create students |
| V6 | seed students |
| V7 | create teacher_subjects |
| V8 | create class_rooms |
| V9 | seed class_rooms |
| V10 | seed grade 11–12 classrooms |
| V11 | add class_rooms.teacher_id |
| V12 | add students.class_room_id |
| V13 | create enrollments |
| V14 | seed enrollments |
| V15 | create attendances |
| V16 | create grades |
| V17 | seed grades |
| V18 | create users |
| V19 | create refresh_tokens |
| V20 | add teachers.user_id |
| V21 | add students.user_id |
| V22 | drop refresh_tokens |
| V23 | create timetables |
| V24 | add timetables.class_room_id |
| V25 | add timetables subject and teacher |
| V26 | create invoices |
| V27 | create payments |
| V28 | create in_app_notifications |
| V29 | create terms |
| V30 | add enrollments.term_id |
| V31 | scope enrollment uniqueness to term |
| V32 | add terms.registration_open |
| V33 | create assignments |
| V34 | create submissions |
| V35 | create guardians |
| V36 | create guardian_students |
| V37 | create fee_structures |
| V38 | add invoices.fee_structure_id |
| V39 | create leave_requests |
| V40 | create holidays |
| V41 | create exam_periods |
| V42 | create check_ins |
| V43 | create absence_excuses |
| V44 | add students.status |
| V45 | create conversations and messages |
| V46 | create announcements |
| V47 | finance integrity: paid and adjustment totals, reversals, idempotency, cancellation, `invoice_adjustments`, `data_migration_notes` |
| V48 | grade, check-in, term and timetable rules; `CHECK` constraints; indexes; `btree_gist` extension |
| V49 | `users.token_version`, `password_changed_at` |
| V50 | classroom on grades and attendance, `rollover_records`, `email_outbox` |
| V51 | `academic_years`, `terms.academic_year_id`, student numbers (existing students numbered in id order) and `admission_date`, status check, emergency contacts, status, classroom and homeroom history (current assignments backfilled), `admission_applications` |
| V52 | `timetable_exceptions`, `rooms`, `exam_sessions` with overlap constraints |
| V53 | grade `status`, publication fields, stored letter and points (existing grades become `PUBLISHED` with the letter they already showed), `grading_scales`, `grade_bands`, `assessment_weights`, `grade_history` |
| V54 | `attendance_policy` (one seeded row), `attendance_history`, `attendance_corrections`, `attendance_alerts` |
| V55 | `scholarships`, `student_scholarships`, `installments`, `payment_reminders`, payment date and reference indexes |
| V56 | `users` suspension columns, `audit_log`, `school_settings` (one seeded row) |
| V57 | assignment `status`, `published_at`, `max_score` (existing rows PUBLISHED); submission review columns; `submission_attempts`; `attachments` |
| V58 | `notification_preferences`, unread notification index |
| V59 | indexes for foreign keys that are searched or checked on delete |
| V60 | `enrollments.subject_code`, `subject_name`, `credits`, `snapshot_backfilled`; existing rows are filled with the subject values current at migration time (blank credits as 1), flagged and noted in `data_migration_notes` |
| V61 | `timetables.valid_from`, `valid_to`; the three overlap constraints now also compare date ranges. Existing slots have no dates |
| V62 | `assignment_grades` (links a submission to the draft grade made from it) |
| V63 | `grade_appeals` (one pending appeal per grade) |

V2, V4, V6, V9, V10, V14 and V17 insert sample data. Do not edit applied migrations; add V64 onward.

**Before applying V47–V60 to a database with data:** take a backup. The database user needs permission to create the `btree_gist` extension. Afterwards review `SELECT * FROM data_migration_notes;`. Older grades and attendance receive the student's classroom as it is at migration time.

## 12. Redis usage

| Key | Value | TTL | Purpose |
| --- | --- | --- | --- |
| `refresh_token:<hash>` | user ID | 7 days | Active refresh tokens, consumed atomically |
| `user_sessions:<user ID>` | set of token hashes | 7 days | Sign out everywhere |
| `session:<session ID>` | user, token hash, times, address, browser | 7 days | Session list |
| `user_session_ids:<user ID>` | set of session IDs | 7 days | A user's sessions |
| `revoked_session:<session ID>` | flag | 7 days | Refuses tokens of an ended session |
| `password_reset_token:<hash>` | user ID | 15 minutes | Pending password resets, consumed atomically |
| `rate:login:account:<email hash>:<address>` | failed attempts | 15 minutes | 5 per account and address |
| `rate:login:address:<address>` | failed attempts | 15 minutes | 30 per address |
| `rate:forgot:address:<address>`, `rate:forgot:account:<email hash>` | requests | 1 hour | 10 per address, 3 per account |
| `rate:reset:address:<address>` | requests | 1 hour | 10 per address |

No caching. A Redis outage makes sign-in and refresh fail; signed-in requests keep working, and an ended session's access token is then accepted until it expires. Local Redis has no password; Compose publishes it on `127.0.0.1` only.

## 13. Scheduled jobs

| Job | Schedule (`app.time-zone`) | Behaviour | Duplication protection |
| --- | --- | --- | --- |
| `OverdueInvoiceScheduler` | 01:00 daily | Marks past-due invoices `OVERDUE`, notifies once | Advisory lock, transaction, `overdue_notified_at` |
| `FeeInvoiceGenerationScheduler` | 02:00 daily | Creates missing invoices for the current term and applies scholarships | Advisory lock and unique index |
| `PaymentReminders` | 07:30 daily | Reminds before an invoice or installment is due | Advisory lock and unique row per invoice and due date |
| `AuditRetention` | 03:00 daily | Off by default. Deletes `audit_log` rows older than `app.audit.retention-days`; no other history table | Single delete statement |
| `OrphanFileCleanup` | 03:30 daily | Lists stored files over 24 hours old with no attachment row; deletes them only if `app.files.orphan-cleanup=true` | Deleting twice is harmless |
| `EmailOutboxScheduler` | every 30 s | Sends queued email; retries after 1, 4, 16, 64 minutes (max 6 h) | Row locks (`SKIP LOCKED`) with a 5-minute lease; delivery is at-least-once |

`app.scheduling.enabled=false` switches all jobs off.

## 14. Authentication and security

- Stateless bearer JWT (HMAC) with a unique ID and token version. CSRF is disabled, appropriate because no cookies authenticate requests.
- Every request re-checks that the account exists, is enabled, has the same token version and that its session was not ended.
- Changes are recorded in the audit log without request bodies.
- BCrypt password hashing. Refresh and reset tokens stored only as hashes.
- Rate limits on login, forgot and reset password (section 12). They use the socket address; behind a reverse proxy, configure forwarded headers or all users share one limit.
- Public: four auth routes, plus Swagger and OpenAPI outside the `prod` profile (there they are off unless `PUBLIC_API_DOCS=true`). `/api/users/**` is ADMIN except `/api/users/me/**`.
- The first admin is created from `admin.seed.*` only when both are set; the password needs at least 8 characters.
- Health: `/actuator/health`, `/liveness` and `/readiness` are public and show status only; component details, `/actuator/info` and `/actuator/metrics` need ADMIN. No other Actuator endpoint is exposed. Readiness covers the database and Redis, not mail.
- PostgreSQL error detail, which can contain stored values, is switched off in driver messages.
- Per-endpoint roles and ownership notes: [docs/API_PERMISSIONS.md](docs/API_PERMISSIONS.md), generated from the code by `scripts/api_permissions.py`.
- Not built: CORS configuration, two-factor sign-in.

## 15. File storage and PDF generation

Assignment and submission files are stored in `app.files.directory` (default `./data/uploads`; `/data/uploads` volume in Docker) under random names; the database keeps the original name, type and size. Types are limited, the first bytes must match the extension, text must contain no null bytes, and files are only served through authenticated endpoints as downloads. A file is removed if its transaction fails or after its deletion commits; a nightly check reports files left behind by a crash and can delete them (section 13). There is no virus scanning, and the directory must be backed up with the database. A single application instance is assumed unless the directory is shared.

Report cards, transcripts, receipts and statements are generated in memory with OpenPDF using Helvetica; Khmer text is not supported. CSV exports are UTF-8 with a byte order mark, and text starting like a spreadsheet formula is prefixed with an apostrophe. Imports accept UTF-8 CSV only (`multipart/form-data`, field `file`), remove that apostrophe again, and reject malformed quoting. A rejected import returns 422 with row numbers as a spreadsheet shows them. Excel files are not read because Apache POI was not available to the build; spreadsheet programs can save as "CSV UTF-8".

## 16. Error handling and validation

`GlobalExceptionHandler` maps domain exceptions, authentication, access denial, validation, malformed requests, unknown routes (404), wrong method (405), media type (415), database rule violations (409 or 400) and throttling (429). Unexpected errors are logged with the request ID and answered with a generic 500. Every log line carries the request ID. Filter-level 401 and 403 responses come from `RestAuthenticationEntryPoint` and `RestAccessDeniedHandler`.

## 17. Environment variables

`.env` (Docker Compose):

| Name | Purpose | Required | Example | Environment |
| --- | --- | --- | --- | --- |
| `DB_NAME` | Database name | Yes | `school-management-system` | Local |
| `DB_USERNAME` | Database user | Yes | `postgres` | Local |
| `DB_PASSWORD` | Database password | Yes | `changeme` | Local |
| `DB_PORT` | Host port for PostgreSQL | No (5432) | `5433` | Local |
| `REDIS_PORT` | Host port for Redis | No (6379) | `6379` | Local |
| `MAIL_SMTP_PORT` | Mailpit SMTP port | No (1025) | `1025` | Local |
| `MAIL_UI_PORT` | Mailpit web port | No (8025) | `8025` | Local |

Docker `app` profile only (also in `.env`):

| Name | Purpose | Required |
| --- | --- | --- |
| `JWT_SECRET` | Token signing key (`openssl rand -base64 48`) | Yes |
| `ADMIN_SEED_EMAIL`, `ADMIN_SEED_PASSWORD` | First administrator | First start only |
| `PUBLIC_API_DOCS` | Publish Swagger | No (false) |
| `GRADES_INITIAL_STATUS`, `FINANCE_REMINDER_DAYS_BEFORE` | Grade review, reminder timing | No (PUBLISHED, 3) |
| `FILES_DIR`, `FILES_MAX_SIZE`, `FILES_MAX_REQUEST_SIZE` | Uploads | No |
| `APP_PORT`, `APP_TIME_ZONE` | Host port, school time zone | No (8080, Asia/Phnom_Penh) |
| `AUDIT_RETENTION_DAYS` | Days of audit log to keep; 0 keeps all | No (0) |
| `FILES_ORPHAN_CLEANUP` | Delete orphaned uploads | No (false) |

`prod` profile outside Compose: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `JWT_SECRET`, `MAIL_HOST` are required; `REDIS_PORT`, `REDIS_PASSWORD`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM`, `CHECKIN_ALLOWED_NETWORKS` are optional.

Application properties (local secrets go in the ignored `application-local.properties`):

| Property | Purpose | Default |
| --- | --- | --- |
| `spring.datasource.url`, `.username`, `.password` | Database | none, required |
| `jwt.secret` | Signing key, at least 256 bits | none, required |
| `admin.seed.email`, `admin.seed.password` | First administrator | blank (no admin created) |
| `jwt.access-token-expiration-ms` | Access lifetime | 900000 |
| `jwt.refresh-token-expiration-ms` | Refresh lifetime | 604800000 |
| `password-reset.token-expiration-ms` | Reset lifetime | 900000 |
| `spring.data.redis.host`, `.port` | Redis | localhost, 6379 |
| `spring.mail.host`, `.port` | SMTP | localhost, 1025 |
| `app.mail.from-address` | Sender | no-reply@school.local |
| `app.mail.outbox.poll-interval-ms`, `.max-attempts`, `.batch-size` | Email queue | 30000, 5, 20 |
| `app.rate-limit.*` | Throttling (`enabled`, limits, windows) | see section 12 |
| `app.security.teacher-scope` | `CLASSROOM` or `SUBJECT` | CLASSROOM |
| `app.grades.initial-status` (`GRADES_INITIAL_STATUS`) | `PUBLISHED`, or `DRAFT` to make review compulsory | PUBLISHED |
| `app.finance.reminder-days-before` (`FINANCE_REMINDER_DAYS_BEFORE`) | Days before a due date that reminders go out | 3 |
| `app.files.directory` (`FILES_DIR`) | Where uploads are stored | `./data/uploads` |
| `app.files.orphan-cleanup` (`FILES_ORPHAN_CLEANUP`) | Delete orphaned uploads | false |
| `app.audit.retention-days` (`AUDIT_RETENTION_DAYS`) | Audit log retention; 0 or at least 90 | 0 |
| `app.files.max-size` (`FILES_MAX_SIZE`), `FILES_MAX_REQUEST_SIZE` | Largest file and request | 5MB, 6MB |
| `app.time-zone` | School time zone | server zone |
| `app.scheduling.enabled` | Scheduled jobs | true |
| `app.checkin.allowed-networks` | Allowed CIDR blocks | loopback only |

## 18. Local development instructions

```bash
# first time only; -n keeps files you already have
cp -n .env.example .env
cp -n src/main/resources/application-local.properties.example src/main/resources/application-local.properties
# edit both; match the database port to DB_PORT
docker compose up -d
./mvnw spring-boot:run
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html` · OpenAPI: `/v3/api-docs` · Mailpit: `http://localhost:8025`

The `local` profile is the default when no profile is chosen.

**Demo data:** with a local application running, `python3 scripts/demo_data.py` creates a small fictional school through the API. It takes `ADMIN_EMAIL`, `ADMIN_PASSWORD` and `DEMO_PASSWORD` from the environment, has no built-in password, writes only to `localhost` and stops if the demo data already exists. See [README.md](README.md).

## 19. Docker configuration

- `docker compose up -d` runs PostgreSQL 16, Redis 7 (health checks and volumes) and Mailpit (`latest` tag), published on `127.0.0.1` only.
- `docker compose --profile app up --build` also builds and runs the application with the `prod` profile.
- `Dockerfile`: Maven build stage, Java 17 runtime, non-root user, health check on `/actuator/health/readiness` (the developer reported the container healthy).
- `.dockerignore`, `.gitignore` and the jar plugin exclude local property files, `.env`, keys and keystores; `bash scripts/check-jar.sh` fails if a built jar contains any.
- CI (`.github/workflows/ci.yml`): checks the permission table is current, `mvn clean verify`, jar content check, coverage report upload; builds the image, starts the Compose application with PostgreSQL and Redis and calls the readiness endpoint; dependency review on pull requests; Dependabot configured.

The workflow and Compose files parse as YAML. **The image build, the Compose application service and the CI workflow have not been run** (no Docker daemon was available, and nothing has been pushed).

## 20. Testing and verified results

### Developer verification before Phase 7 (code at `0a9c23b`, schema V60)

Reported by the developer; the test and coverage figures were also read from the project's `target/` reports.

| Item | Result |
| --- | --- |
| `./mvnw clean verify` | Successful: 536 tests, 0 failures, 0 errors, 0 skipped |
| Coverage (JaCoCo through `pom.xml`) | instructions 91.6% (35951/39269), branches 77.7% (2046/2632), lines 92.4% (7291/7894), methods 88.2% (1799/2040); 435 classes analyzed |
| Migrations | All 60 validated; existing database upgraded from V46 to V60 |
| Containers | Application, PostgreSQL, Redis and Mailpit healthy |
| Actuator, Swagger UI | Health, liveness and readiness `UP`; Swagger UI works |
| `scripts/check-jar.sh` | Passed |
| Local configuration | JWT secret and admin seed settings fixed locally |
| GitHub Actions, signed-in workflows | Not confirmed |

### Phase 7, 1 December 2026 (schema V63, build environment)

| Item | Result |
| --- | --- |
| `mvn -o clean test` with a reduced build file, `ActuatorApiTest` excluded | **550 tests in 76 report files, 0 failures, 0 errors, 0 skipped** |
| Not run | `ActuatorApiTest` (3 tests): the Actuator library was not available |
| Coverage (JaCoCo 0.8.11 agent, Java 21, same run) | instructions 91.8% (38970/42452), branches 77.1% (2265/2938), lines 92.9% (7860/8464), methods 88.4% (1924/2176), classes 98.9% (460/465) |
| Packaging | A plain jar (jar plugin 3.3.0, tests skipped) passed `scripts/check-jar.sh`. The build environment holds no local settings file, so this run could not catch a leaked one. **The executable jar was not built** |
| Startup | `prod` profile from that jar on an empty database: 63 migrations applied; `/v3/api-docs` lists 283 operations |
| Demo data script | First run created the data; second run changed nothing |
| Signed-in checks on that run | Dashboard for all four roles, missing work, gradebook, slot roster, appeal create and decide, class performance, slot end and password reset answered as expected; the student's roster and self-decision calls were refused (403) |
| Postman | 308 requests; every one of the 283 operations has a matching request (compared with the controllers). The new requests were **not run** in Newman or Postman |
| `./mvnw clean verify`, Docker, CI, upgrade of the existing database to V63 | **Not run** for Phase 7 |

### Post-merge verification, 2 December 2026 (`main` at `5698e14`, build environment)

| Item | Result |
| --- | --- |
| Tests (reduced offline build, `ActuatorApiTest` excluded) | **550 tests, 0 failures, 0 errors, 0 skipped** (re-run on the merged code) |
| Coverage (JaCoCo) | instructions 91.8%, branches 77.2%, lines 92.9% (7860/8464), methods 88.4% |
| Live workflow and role checks on an isolated demo database | **85 of 85** behaved as designed: admissions, excuses and corrections, assignment to gradebook, grade lifecycle, appeals, finance with reversal and idempotent payment, password reset and session revocation, messaging, role boundaries |
| Defect fixed | A PDF receipt requested with `Accept: application/json` returned 500; it now returns 406 (`GlobalExceptionHandler`, assertion added to `FinanceFeatureApiTest`) |
| Still not run | `./mvnw clean verify`, Docker, Actuator, CI, `scripts/check-jar.sh` on the executable jar, dependency scan |

### Earlier phases

| Item | Result on 30 November 2026 |
| --- | --- |
| Baseline before changes (developer machine) | 41 classes, 340 tests, 0 failures |
| After Phase 1: `mvn -o clean test` | 52 classes, 430 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 2: `mvn -o clean test` | 59 classes, 461 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 3: `mvn -o clean test` | 63 classes, 480 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 4, first part: `mvn -o clean test` | 64 classes, 489 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 4, second part: `mvn -o clean test` | 65 classes, 497 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 4, third part: `mvn -o clean test` | 66 classes, 504 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 4, last part: `mvn -o clean test` | 68 classes, 519 tests, 0 failures, 0 errors, 0 skipped |
| After Phase 5 (partial): `mvn -o clean test` | 69 classes, 522 tests, 0 failures, 0 errors, 0 skipped |
| Structured logging | `InputLimitsApiTest` run with the production log format printed ECS JSON lines carrying `requestId` |
| After the first Phase 6 changes: `mvn -o clean test` | 69 classes, 522 tests, 0 failures, 0 errors, 0 skipped |
| Final run of Phases 5 and 6: `mvn -o test` with a reduced build file, `ActuatorApiTest` excluded | **533 tests, 0 failures, 0 errors, 0 skipped** |
| Not run | `ActuatorApiTest` (3 tests): the Actuator library was not available |
| Coverage (JaCoCo 0.8.11 agent, Java 21, same run) | instructions 91.5% (35917/39269), branches 77.2% (2032/2632), lines 92.4% (7291/7893), methods 88.0% (1796/2040), classes 99.1% (431/435) |
| Coverage through `pom.xml` (`jacoco-maven-plugin` 0.8.15) | **Not run** |
| Environment | Java 21 compiling for Java 17, PostgreSQL 16, Redis 7, supplied through `TEST_DB_URL` and `TEST_REDIS_*` |
| Migrations | Clean install and upgrade from V46 (through V60) verified |
| Packaging | A plain jar built offline (tests skipped, distribution's jar plugin 3.3.0) passed `scripts/check-jar.sh`; a deliberately added local property file made the check fail. **The Spring Boot executable jar was not built** |
| Startup | `prod` profile from that jar and the dependency jars on an empty database: 60 migrations applied, login and `/v3/api-docs` answered (without Actuator) |
| Demo data script | First run created the data; second run changed nothing |
| Postman | 292 requests cover all 272 operations. Newman ran the read requests as each of the four roles: no server errors in the non-admin runs; the admin run gave 101 successes, 12 expected 403 and 12 expected 404 |
| Diagrams | The 8 Mermaid diagrams in `docs/` rendered. `schema.dbml` tables, columns and reference count compared with the database; its **syntax was not checked** with a DBML tool |
| Docker image, Compose app, CI, screenshots | **Not run or taken** |

The reduced build file only drops the Actuator dependency and plugins that could not be downloaded; it is not part of the project. Integration tests use their own throwaway databases and Redis database 15, never the development data. By default they start Testcontainers (Docker needed):

```bash
./mvnw clean verify
```

## 21. Performance improvements

Indexes on foreign keys and common filters (V48, V50); grouped queries replace per-row queries in reports, the teacher dashboard and rollover checks; batch fetch size 50; page size capped at 100. Outstanding, collection and revenue reports and the dashboard overdue figure are now totalled by the database (the outstanding page and its totals come from one statement). The collections CSV export still loads every row in its range (at most 3 years), and the reminder and overdue jobs still look up some details per invoice. No new indexes or caching. Nothing was benchmarked.

## 22. Implementation changelog

| Date | Change |
| --- | --- |
| 1 Dec 2026 | Phase 7: role and workflow refinement (details in sections 5–11 and [audit](docs/AUDIT.md) section 8). Migrations V61–V63; no new dependencies or settings. **Behaviour changes:** rejecting leave or an excuse needs a note; teachers reach classes only through slots in force today; slot lists hide ended slots; parents no longer see excuses for children no longer linked; rollover cycles are per academic year. |
| 30 Nov 2026 | Final phases 5 and 6: enrollment subject snapshot (V60), locked-result and scheduling rules, database finance reports, jar and image secret exclusions, audit retention and export auditing, orphan file check, Actuator and JaCoCo configuration, container health check and CI start-up check, OpenAPI role and error documentation, Postman variables, demo data additions, diagrams. New dependency: `spring-boot-starter-actuator`. New settings: `AUDIT_RETENTION_DAYS`, `FILES_ORPHAN_CLEANUP`. **Behaviour changes:** some edits that succeeded before now answer 409 (graded or attended enrollments, locked scales and weights, term moves, timetable, holiday, leave and exam clashes); schedules can report `REPLACED_BY_EXAM`; changing a subject no longer changes past results. |
| 30 Nov 2026 | Phase 6: Swagger groups and operation summaries, `scripts/demo_data.py`, `README.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE.md`, `docs/SWAGGER_SCREENSHOTS.md`. |
| 30 Nov 2026 | Phase 5, first part: text and password length limits (an over-long password returned 500 and now returns 400), foreign-key indexes (V59). No new dependencies or settings. |
| 30 Nov 2026 | Phase 4, last part: student and teacher CSV import (check-only mode, row-level errors) and export. No migration, new dependency or setting. |
| 30 Nov 2026 | Phase 4, third part: unread notifications and mark-all-read, per-category preferences, email delivery status and retry, unified calendar, role dashboards. Migration V58; no new dependencies or settings. |
| 30 Nov 2026 | Phase 4, second part: assignment drafts and publishing, maximum score, feedback, return and resubmission with kept attempts, private file attachments. Migration V57; no new dependencies. New settings: `FILES_DIR`, `FILES_MAX_SIZE`, `FILES_MAX_REQUEST_SIZE`. **Behaviour changes:** publishing an assignment (including creating one that is not a draft) notifies enrolled students; teachers also see their own assignments outside their current subjects. |
| 30 Nov 2026 | Phase 4, first part: account search, suspension and reactivation, session list and revocation, audit log, school settings and letterheads. Migration V56; no new dependencies or settings. **Behaviour change:** signing out now also stops that session's access token. |
| 30 Nov 2026 | Phase 3: attendance history, corrections, alert rules, summaries, calendar and CSV export; scholarships and discounts, installment plans, PDF receipts and statements, outstanding, collection and revenue reports, payment reference lookup, reminders. Migrations V54–V55; no new dependencies. New settings: `FINANCE_REMINDER_DAYS_BEFORE`. **Behaviour changes:** absences now notify parents (switchable); an invoice with an installment plan cannot have its due date or amount edited; generated invoices receive active scholarships. |
| 30 Nov 2026 | Phase 2: academic years and closure, admissions, student numbers, emergency contacts, lifecycle and homeroom history, lesson changes and substitutes, exam rooms and sessions, grading scales, weights, review workflow, history and transcripts. Migrations V51–V53. **Breaking:** correcting a published grade needs `reason`; published grades cannot be deleted (return them first); report cards, class performance and student dashboards use published grades and skip legacy duplicates; students with history, and teachers or classrooms recorded in history, cannot be deleted. |
| 30 Nov 2026 | Phase 1: fixed C1–C5, H1–H12, M1–M18 and most Low findings plus N1 (conversations could not be started). Migrations V47–V50. 4 new endpoints (cancel, adjustments ×2, reversal). New: `prod` profile, Dockerfile, CI, request IDs, email queue, rate limiting. Breaking: stricter authorization and validation, page size limit, attendance-summary response has more fields, everyone must sign in again. |
| 30 Nov 2026 | Audit only. Added `docs/AUDIT.md`, rebuilt this summary, ignored `.m2-local/`. No source, test, migration or API change. No breaking changes. |
| Earlier | Previous summary reviewed `main` at `26a647b` (same source as current `development`; only the summary differed). |

**Files changed in Phase 7** (`git diff 0a9c23b 94bb954` is the full record)

- New: package `gradeappeal`; `assignment/{AssignmentGrade,AssignmentProgress*,Gradebook*}` with their records; `auth/{PasswordResetMailer,PasswordResetRequestedEvent,PasswordResetSender}`; `dashboard/{StudentOverview,StudentOverviews}`; `notification/NotificationText`; `rollover/RolloverCycles`; `schedule/SlotRoster*`; `timetable/EndTimetableRequest`; migrations V61–V63.
- Changed: `absence, assignment, attendance, attendancecorrection, auth, common/security, dashboard, enrollment, examsession, grade, leave, messaging, notification, report, rollover, schedule, student, teacher, timetable`; `api-permissions.properties`.
- Tests: `TimetableHistoryApiTest`, `AccountAndFamilyAccessApiTest`, `GradebookAndAppealApiTest` (new); `YearEndApiTest` and unit tests updated.
- Docs: this file, `README.md`, `docs/`, `schema.dbml`, Postman collection.

**Files changed in the final phases (5 and 6)** (Java paths relative to the base package; `git diff 9c99284` is the full record)

- New: `academicyear/TermMoveRule`, `assignment/OrphanFileCleanup`, `attendance/AttendedEnrollments`, `audit/AuditRetention`, `common/config/ApiDocumentation`, `enrollment/EnrollmentRecords`, `examsession/{ExamBookings,ExamClashRule}`, `finance/FinanceQueries`, `grade/{GradedEnrollments,LockedGrades}`, `grading/{LockedResults,ScaleKeepingTermMoves}`, `holiday/HolidayRule`, `invoice/InvoiceTotals`, `leave/{TeacherAvailability,TeacherDutyRule}`, `schedule/LessonBookings`, `timetable/{SlotBooking,TimetableChangeRule}`.
- Changed: services, repositories or entities in `academicyear, assignment, attendance, audit, calendar, dashboard, enrollment, examsession, finance, grade, grading, holiday, invoice, leave, report, room, schedule, timetable, transcript`; `common/config/SecurityConfig`; examples on `LoginRequest`, `StudentRequest`, `EnrollmentRequest`, `InvoiceRequest`, `PaymentRequest`, `AdjustmentRequest`.
- Resources: `application.properties`, `api-permissions.properties`, `V60__enrollment_subject_snapshot.sql`.
- Tests: `RecordIntegrityApiTest`, `ScheduleIntegrityApiTest`, `FinanceReportQueryApiTest`, `ApiDocumentationTest`, `OrphanFileCleanupTest`, `ActuatorApiTest` (new); five existing classes updated.
- Build and docs: `pom.xml`, `Dockerfile`, `docker-compose.yml`, `.env.example`, `.dockerignore`, `.gitignore`, CI workflow, `scripts/{check-jar.sh,api_permissions.py,demo_data.py}`, Postman collection, `schema.dbml`, `README.md`, `docs/`.

## 23. Known limitations

- Single school. One time zone.
- Attendance alerts are not withdrawn when a record is corrected, and each threshold alerts once a term. Excused absences do not count towards it.
- Scholarships apply when fee invoices are generated or when requested; awarding or revoking one does not change existing invoices by itself.
- The outstanding report shows balances as they are today, not as of a past date.
- Receipts, statements and report documents show the school name; JSON and CSV reports carry no currency.
- The audit log grows without limit unless retention is configured, records the socket address (see forwarded headers above) and does not record failed sign-in attempts refused by the rate limit before a controller.
- Sessions started before this change are not listed until their next refresh.
- CSV import covers students and teachers only, creates new records only (no updates), and reads CSV, not .xlsx. Exports include personal data: share the files carefully.
- Calendar and dashboard filter some lists in memory; this suits one school. Exam sessions are visible to every teacher, as before.
- An exam replaces the class's own weekly lesson at that time. Upcoming lesson changes pin their slot.
- Editing a timetable slot that is in force changes it in place, including how its past weeks read. To keep history, end the slot and create a new one. Deleting a slot that has not ended removes it.
- Accounts are created one at a time. Grade appeals do not notify teachers. The gradebook step skips a submission whose enrollment already has a grade of that type on that date.
- Enrollment snapshots made by V60 hold the subject values current at that time, not historical ones (`snapshot_backfilled`). A wrong snapshot is corrected only through a new enrollment.
- Locked grades also block changes to the default grading scale.
- Uploaded files are not scanned for viruses; Office files are only checked for the ZIP signature. Assignment scores reach the gradebook only when the author sends them.
- Changing a scale or weights of an open year recalculates transcript results; letters already published on individual grades do not change. Terms without an academic year follow the default scale.
- Editing the weekly timetable does not check it against one-off lesson changes, and lesson changes do not check exam sessions or invigilation.
- Admissions have no public application form.
- Classroom history before V50 is approximated. Legacy duplicate grades are left out of averages.
- Rollover is recorded against an academic year but is a separate step from closing that year. Without a recent academic year it falls back to the calendar year.
- Email delivery is at-least-once.
- PDF uses Helvetica, so Khmer text does not render.
- New databases still receive the old sample rows (L11).
- Open items are listed in [docs/AUDIT.md](docs/AUDIT.md), section 6.

## 24. Manual setup requirements

1. Back up the database (and the uploads directory), then start the application to apply the pending migrations (V61–V63 on a V60 database); on a database older than V47 also review `data_migration_notes`.
2. Create `.env` and `application-local.properties` if you do not have them (do not overwrite existing ones).
3. Give teachers a timetable slot in force or a homeroom, otherwise they see no students.
4. Use a long random `jwt.secret`; change any weak or shared admin password.
5. Set `app.checkin.allowed-networks` to the school's real network; configure real SMTP outside local development.
6. Run `git rm --cached .DS_Store` if you want it out of the repository.
7. With Docker running: `./mvnw clean verify`, then `bash scripts/check-jar.sh`, then `docker compose --profile app up --build` and open `http://localhost:8080/actuator/health/readiness`.
8. Walk through the signed-in workflows for each role (section 27).
9. Take the screenshots in [docs/SWAGGER_SCREENSHOTS.md](docs/SWAGGER_SCREENSHOTS.md) and paste `schema.dbml` into a DBML viewer to confirm it opens.
10. Confirm the CI run on `main` succeeds. On GitHub, enable the dependency graph for the dependency-review job.

## 25. Remaining improvements

Phase 7 (role and workflow refinement):

| Finding | Status |
| --- | --- |
| Account suspension and sessions, admission to enrollment, year closure, withdrawal and transfer, duplicate enrollment prevention, history snapshots, finance, CSV, bulk attendance and corrections, substitutes, leave self-approval prevention, messaging checks, registration windows, family transcript, receipts and installments | Already working; unchanged |
| Admin password reset, dated timetables, per-year rollover, slot roster, assignment progress and gradebook, grade appeals, rejection reasons, parent report card, homeroom class report, dashboard gaps | Implemented and tested |
| Bulk account creation (needs long-lived invitation tokens), supporting documents on excuses, Excel, Khmer PDF, QR attendance | Deferred |
| Course prerequisites and class-time conflict checks at enrollment, parent-teacher appointments | Out of scope |

Status by work area for Phases 5 and 6 (Actuator, coverage, jar and Compose items were later confirmed by the developer, section 20):

| Area | Status |
| --- | --- |
| Academic and scheduling integrity | Implemented and verified (tests) |
| Finance report queries | Implemented and verified (tests); not benchmarked |
| Audit retention, export auditing, orphan file check | Implemented and verified (tests) |
| Jar content exclusions | Implemented; `check-jar.sh` passed on the developer's jar |
| OpenAPI descriptions, permission table, Postman, demo data | Implemented and verified |
| Actuator, container health check, Maven coverage plugin | Confirmed by the developer |
| CI changes and GitHub Actions run | Unconfirmed |
| Executable jar, Docker image, Compose start-up | Confirmed by the developer for Phase 6; not repeated for Phase 7 |
| `schema.dbml` syntax check, screenshots | Blocked: the tools were refused by the assistant's safety check; do by hand |
| Excel files, Khmer PDF text, QR attendance, virus scanning, moving sample rows out of migrations | Deferred |

- [ ] Developer verification of Phase 7 (section 24, steps 1 and 7–10)

## 26. Intentionally excluded features

Frontend, microservices, message brokers, Elasticsearch, Kubernetes, event sourcing, real payment gateways, multi-tenancy, biometrics, GPS tracking, video and social features, payroll, transport and library systems: outside the scope of a single-school modular monolith.

## 27. Portfolio demonstration instructions

Sign in as the seeded admin → create an academic year and term → review and enroll an applicant → assign subjects and create accounts → build a timetable → enroll students → record attendance → save draft grades, submit and publish them → download a report card and transcript → schedule an exam and a substitute → correct an attendance record → award a scholarship, issue an invoice, split it into installments, record a payment, print the receipt and reverse it → show the dashboards and reports. Then show the newer flows: end a timetable slot and add its replacement; mark assignment submissions and send them to the gradebook; appeal a grade as the student and correct it as staff; reset a password as the admin.

Related: [README](README.md) · [Architecture](docs/ARCHITECTURE.md) · [Database diagram](docs/DATABASE.md) · [Screenshot checklist](docs/SWAGGER_SCREENSHOTS.md) · [Audit](docs/AUDIT.md) · [Postman collection](postman/school-management-system.postman_collection.json) (308 requests) · [Check-in details](docs/CHECKIN_CHECKOUT.md) · [Fees and payments](docs/FEE_AND_PAYMENT.md) · [Email](docs/EMAIL.md) · [Role planning note](docs/ROLE_AUTH.md)

## 28. Developer tools: code graph (Graphify and Obsidian)

Optional. Not part of the application, `pom.xml`, the Docker image or CI.

| Item | Status (1 December 2026) |
| --- | --- |
| Graphify | 0.9.123 (PyPI `graphifyy[sql]`, [official repository](https://github.com/Graphify-Labs/graphify)). Installed and run in the Cowork device sandbox (Linux, Python 3.12), which does not keep it between sessions. **Not installed on macOS itself** |
| Obsidian | `Obsidian.app` is present in `/Applications`. Opening the vault there has not been checked |
| Knowledge graph | `graphify-out/graph.json`; overview `graphify-out/GRAPH_REPORT.md`; picture `graphify-out/graph.html` |
| Obsidian vault | `graphify-out/obsidian/` (full path: `/Users/amcheachamroeun/Documents/Personal/spring-boot/school_management_system/graphify-out/obsidian`) |
| Coverage | 838 files: all 773 Java files (including tests), all 63 SQL migrations, 2 Python scripts. 5,758 nodes, 24,817 edges, 231 communities |
| Last refresh | Synchronized with the Phase 7 source: graph and Obsidian export (5,989 notes: one per node and community). Checked: every Java and SQL file under `src/` is indexed, the new classes have notes, and no node or note points to a missing file. 118 leftover notes from earlier exports were moved to `graphify-out/_to_delete_stale_notes/` (safe to delete). Documentation is not indexed (code-only mode) |
| Excluded | Everything not allowed by `.graphifyignore`: `.env`, `application*.properties`, `.git/`, `.m2-local/`, `target/`, `data/`, binaries, documentation, earlier graph output |
| Privacy | Code-only parsing on the computer; no AI model or API key (`GRAPHIFY_BACKEND=none`), query log off. Installing downloads packages from the internet |

`graphify-out/` and `.obsidian/` are ignored by Git.

### Commands

| Purpose | Command |
| --- | --- |
| Generate | `bash scripts/graph.sh build` |
| Refresh | `bash scripts/graph.sh refresh` (`--force` after deleting or moving code) |
| Search | `bash scripts/graph.sh query "how are payments reversed" --budget 800` |
| Impact | `bash scripts/graph.sh affected "InvoiceRepository" --depth 1` |
| One file or type | `bash scripts/graph.sh explain "InvoiceRepository"` |
| Connection | `bash scripts/graph.sh path "<node id>" "<node id>" --undirected` |
| Hubs, cycles | `bash scripts/graph.sh god-nodes --top 10`, `bash scripts/graph.sh cycles` |

The script installs the pinned version with `uv` (or `pipx`) when it is missing, then runs Graphify. Recommended Cowork workflow: see [CLAUDE.md](CLAUDE.md), "Session workflow".

### Open in Obsidian

Open Obsidian, choose **Open folder as vault**, and select the vault path above. Start from a class note (for example `InvoiceService`) and use **Open local graph**; the full graph of several thousand notes is slow and hard to read. The vault is regenerated output: keep your own notes elsewhere.

### Manual setup (only to use it in your own terminal)

```bash
brew install uv
cd /Users/amcheachamroeun/Documents/Personal/spring-boot/school_management_system
bash scripts/graph.sh refresh
```

### Known limitations

- Documentation is not in the graph (code-only mode): read `SUMMARY.md`, `docs/` directly.
- Queries match words in names, not meaning, and can pick unrelated nodes. Use class or method words.
- `INFERRED` edges (about 18%) are not proven; HTTP routes, SQL inside strings and Spring wiring may be missing.
- Without AI labelling, groups are numbered or named after their busiest node, often a library import.
- SQL support covers schema objects; column detail is limited.
- The graph describes the working copy at the time it was built; it does not refresh by itself.
- In Cowork, files cannot be deleted without permission, so some stale generated files can remain after a refresh.
