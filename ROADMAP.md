# Roadmap: Phase 2 — Beyond the Core

Phase 1 is done: Student/Teacher/Subject/Classroom/Enrollment/Grade/Attendance/Timetable/
Invoice CRUD, JWT auth with role-based + ownership scoping, `/me` endpoints for
student and teacher, an admin dashboard, in-app notifications, and reports.

This phase is the stuff a *real* school would ask for next — the features that
turn "a CRUD app" into "the system the school actually runs on." Same rule as
before: do them in order, each step only needs what came before, and each still
follows Entity → Repository → DTO → Service → Controller → Validation →
Exception → Tests where it introduces a real new entity.

---

## Step 1 — Academic Term / School Year

**Why first:** this is the one piece of data model every later step either
needs directly or benefits from. Right now "this term" is faked everywhere —
the admin dashboard and teacher dashboard both use `EnrollmentStatus.ACTIVE`
as a stand-in for "currently enrolled this term" because there's no actual
term concept. Fixing that once, at the bottom, means every later feature
(registration windows, fee templates, report cards) has real data to hang off.

**What to build:**
1. **Entity:** `Term` (id, name e.g. "Fall 2026", startDate, endDate, isCurrent).
2. Add `term_id` to `enrollments` (migration + `schema.dbml` update).
3. Admin-only CRUD for terms; exactly one `Term` can be `isCurrent = true` at
   a time (enforce in the Service, not the DB).
4. Go back and swap the `EnrollmentStatus.ACTIVE` stand-ins in the admin
   dashboard / teacher dashboard / reports for a real `term_id = currentTerm`
   filter.

**Role impact:** Admin (manages terms). Invisible to Teacher/Student directly,
but makes Steps 2, 6, and 7 possible.

---

## Step 2 — Student self-service course registration

**Why now:** today an Admin has to manually create every `Enrollment` row.
In a real school, students pick their own electives during a registration
window.

**What to build:**
1. Add `registrationOpen` boolean to `Term` (or reuse date range vs. today).
2. `GET /api/subjects/available` — subjects a student isn't already enrolled
   in, for the current term.
3. `POST /api/enrollments/self` (student-only) — creates an `Enrollment` for
   themselves, only while the term's registration window is open.
4. Keep the existing admin `POST /api/enrollments` for manual overrides.

**Role impact:** Student (self-serve registration), Admin (still has the
override).

---

## Step 3 — Homework / Assignments

**Why now:** Grades today only capture exam scores — there's no concept of
"here's the homework, here's what you turned in," which is most of what a
teacher actually posts day-to-day.

**What to build (full 8-step recipe — this is a real new feature):**
1. **Entities:** `Assignment` (subject, teacher, title, description, dueDate),
   `Submission` (assignment, student, submittedAt, content/fileUrl, status).
2. **Repositories:** standard, plus `findBySubject_IdAndDueDateAfter` etc.
3. **DTOs:** `AssignmentRequest/Response`, `SubmissionRequest/Response`.
4. **Service:** teacher creates assignments for subjects they teach (reuse
   the `teacherTeachesSubject` check from Step 1 of Phase 1); students submit
   only to assignments in subjects they're enrolled in.
5. **Controller:** `POST/GET /api/assignments`, `POST /api/assignments/{id}/submissions`,
   `GET /api/assignments/{id}/submissions` (teacher view).
6. **Validation:** can't submit after `dueDate` (or flag as late, your call).
7. **Exception handling:** `AssignmentNotFoundException`, etc.
8. **Tests.**

**Role impact:** Teacher (posts work, reviews submissions), Student (sees
what's due, submits it).

---

## Step 4 — Bulk operations for teachers

**Why now:** no teacher wants to click "mark attendance" 30 times per class,
once per student. This is a pure quality-of-life fix on an existing feature,
not a new one.

**What to build:**
1. `POST /api/attendances/bulk` — body is a list of
   `{ enrollmentId, status }` for one `attendanceDate`; one teacher-ownership
   check up front (same classroom/subject), then one `saveAll`.
2. `POST /api/grades/bulk` — same shape, for posting a whole exam's scores
   at once.
3. No new entity — this is a new Controller/Service method on the existing
   Grade/Attendance features.

**Role impact:** Teacher only (time-saver).

---

## Step 5 — Parent/Guardian role and portal

**Why now:** parents are a primary stakeholder in any real school system and
there's currently no way for them to see anything. The scoping pattern is
identical to what Student already has — this step is mostly "copy the
pattern," not new design.

**What to build:**
1. Add `PARENT` to `Role`.
2. **Entity:** `Guardian` (linked to a `User`) with a `Set<Student>` (a
   many-to-many join table, parent can have multiple kids, a kid can have
   multiple guardians).
3. `CurrentUserProvider`: add `isParent()` / `getOwnStudentIds()` (plural,
   unlike the student/teacher singular versions).
4. Reuse the existing ownership checks in Grade/Attendance/Invoice services —
   extend `assertCanAccess` so a parent can read (not write) any of their
   linked students' records.
5. `GET /api/parents/me` — list of linked children + each one's summary
   (same shape as `StudentMeResponse`, scoped per child).
6. Notifications: when `GradeNotificationListener` / `OverdueInvoiceScheduler`
   fire, also notify linked guardians, not just the student.

**Role impact:** Parent (new, read-only portal), Student/Admin (unaffected).

---

## Step 6 — Fee structure templates + automated invoicing

**Why now:** today an Admin creates every `Invoice` by hand. Real schools
have standard fees per grade/term ("Grade 5 Term Fee: $500") that should
generate invoices automatically.

**What to build:**
1. **Entity:** `FeeStructure` (classRoom or gradeLevel, term, description,
   amount).
2. Admin-only CRUD for fee structures.
3. A scheduled job (same shape as `OverdueInvoiceScheduler`) that, when a
   new `Term` becomes current, generates one `Invoice` per enrolled student
   per applicable `FeeStructure`.
4. Keep the existing manual `POST /api/invoices` for one-off charges.

**Role impact:** Admin (defines fee rules once instead of per-student),
Student (sees invoices appear automatically each term).

---

## Step 7 — Report cards (PDF export)

**Why now:** this is the single most "real school" artifact there is, and
now that Step 1 gives you a real `Term` to scope by, it's straightforward:
pull every Grade for a student in a term, across all subjects, and render it.

**What to build:**
1. Add a PDF library (e.g. OpenPDF or iText).
2. `GET /api/students/{id}/report-card?termId=` — admin/teacher access;
   `GET /api/students/me/report-card?termId=` — student's own.
3. Service pulls grades grouped by subject (same aggregation shape as
   `ReportServiceImpl.getClassPerformance`, just scoped to one student
   instead of one classroom) and renders a PDF response.
4. No new entity — read-only, like Phase 1's reports.

**Role impact:** Student (downloads own), Teacher/Admin (downloads for any
student they're allowed to see).

---

## Step 8 — Account self-service (profile + password)

**Why now:** right now only an Admin can update a Student/Teacher's contact
info, and there's no way for a user to change their own password or recover
a forgotten one. Small, bounded, and doesn't depend on anything above.

**What to build:**
1. `PATCH /api/users/me/password` — change password (old password + new).
2. `POST /api/auth/forgot-password` / `POST /api/auth/reset-password` — email
   a reset token via the existing `EmailService` (Mailpit), redeem it once.
3. `PATCH /api/students/me` / `PATCH /api/teachers/me` — self-service edit of
   non-sensitive fields (phone number), reusing the existing `getOwnStudentId`
   pattern instead of requiring Admin.

**Role impact:** All three roles.

---

## Suggested order recap

| Step | Feature | Primarily for |
|---|---|---|
| 1 | Academic Term | Admin (foundation for 2, 6, 7) |
| 2 | Student self-registration | Student |
| 3 | Homework / Assignments | Teacher + Student |
| 4 | Bulk attendance/grades | Teacher |
| 5 | Parent/Guardian portal | Parent (new role) |
| 6 | Fee templates + auto-invoicing | Admin + Student |
| 7 | Report cards (PDF) | Student + Teacher/Admin |
| 8 | Account self-service | All |

Step 1 first, same reasoning as Phase 1's security fix — it's a data-model
gap that quietly makes several already-built features (dashboard, teacher
dashboard, reports) more correct, and unlocks Steps 2/6/7 cleanly.
