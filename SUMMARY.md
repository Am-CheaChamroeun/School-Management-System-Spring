# School Management System — Project Summary

> Central source of truth for the backend's current state.
> Last verified **30 November 2026** on branch `development`, commit `bc61fb1`.
> **141 API operations · 29 controllers · 27 application tables · 46 Flyway migrations.**
> Automated tests have **not** been run in this verification. See section 20 and the [audit report](docs/AUDIT.md).

## 1. Project overview

A Spring Boot REST backend for a single school, covering accounts, student, teacher and guardian records, academic terms, enrollment, timetables, attendance, grades, assignments, communication and fees. Four roles: `ADMIN`, `TEACHER`, `STUDENT`, `PARENT`. There is no frontend; Swagger UI is the demonstration interface.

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

Library versions are those inside the packaged jar of 23 October 2026.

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
- Events: `GradePostedEvent`, `AnnouncementPublishedEvent` (plain async listeners) and `RolloverCompletedEvent` (after commit).
- Only rollover, absence-excuse approval and conversation start/send declare `@Transactional`.

## 4. Project structure

Base package `school_management_system.com.school_management_system` under `src/main/java`. Each feature package holds its controller, service, entity, repository, DTOs and exceptions.

`absence, announcement, assignment, attendance, auth, checkin, classroom, common (config, exception, response, security), dashboard, enrollment, examperiod, feestructure, grade, guardian, holiday, invoice, leave, messaging, notification, report, rollover, student, subject, teacher, term, timetable, user`

Other: `src/main/resources/db/migration`, `src/test/java`, `postman/`, `docs/`, `schema.dbml`, `docker-compose.yml`.

## 5. Implemented feature inventory

Authentication with JWT and refresh tokens; password recovery and change; account provisioning; student, teacher, guardian, classroom and subject management; terms with registration windows; admin and self enrollment; weekly timetables; holidays; exam periods; subject attendance; leave requests; absence excuses; IP-restricted check-in/out; grades with bulk entry; assignments and text submissions; PDF report cards; announcements; parent–teacher messaging; year-end rollover; fee structures with daily invoice generation; invoices, partial payments and overdue flagging; admin, teacher, student and parent dashboards; class-performance and attendance reports; in-app notifications and email.

**Not implemented** (see section 25): academic years, admission, lifecycle history, grade workflow and transcripts, attendance corrections, discounts, reversals, receipts, school settings, bulk import/export, audit log, file attachments.

## 6. Detailed business modules

### Authentication (`auth`)

- **Purpose:** Sign users in.
- **Functionality:** Email and password login returns a JWT access token and a refresh token. Refresh rotates the token pair. Logout revokes the submitted refresh token. Users can reset a forgotten password using an expiring emailed token.
- **Endpoints:** 5 under `/api/auth`.
- **Roles used:** Public; Any signed-in.
- **Rules:** Access 15 min, refresh 7 days, reset 15 min; tokens stored hashed in Redis.
- **Tables:** users.
- **Depends on:** notification.
- **Status:** Working; hardening needed (H3–H7).

### User accounts (`user`)

- **Purpose:** Provision logins.
- **Functionality:** The four roles are `ADMIN`, `TEACHER`, `STUDENT`, and `PARENT`. Administrators create login accounts for existing teacher, student, and guardian profiles through `/api/users`. Guardian accounts use the `PARENT` role. A configured administrator account is seeded at startup if it is missing. Signed-in users can change their password by supplying the current one.
- **Endpoints:** 4 under `/api/users`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Email copied from profile; password min 8.
- **Tables:** users, students, teachers, guardians.
- **Depends on:** student, teacher, guardian.
- **Status:** Partial: no suspend, reactivate, admin reset or session control.

### Students (`student`)

- **Purpose:** Student profiles.
- **Functionality:** Create, list, view, update, and delete profiles with name, email, date of birth, phone, classroom, and status. The directory defaults to `ACTIVE` and can show `GRADUATED` students. Students can update their own phone number.
- **Endpoints:** 9 under `/api/students`.
- **Roles used:** ADMIN; STUDENT; Any signed-in; ADMIN, TEACHER.
- **Rules:** Status ACTIVE or GRADUATED; capacity not checked (M5).
- **Tables:** students.
- **Depends on:** classroom.
- **Status:** Working; no admission or lifecycle history.

### Teachers (`teacher`)

- **Purpose:** Teacher profiles.
- **Functionality:** Manage teacher profiles and assign multiple subjects to a teacher. Teachers can update their own phone number. Subject assignments are used in scheduling, grading, attendance, and assignment permissions.
- **Endpoints:** 8 under `/api/teachers`.
- **Roles used:** ADMIN; TEACHER; Any signed-in.
- **Rules:** Subject assignments drive permissions.
- **Tables:** teachers, teacher_subjects.
- **Depends on:** subject.
- **Status:** Working.

### Guardians and parents (`guardian`)

- **Purpose:** Parent contacts and links.
- **Functionality:** Manage guardian contact records and link guardians to multiple students. These links determine the parent's dashboard, student record access, absence excuses, and messaging eligibility. The parent dashboard returns a summary for each linked child.
- **Endpoints:** 7 under `/api/guardians`, `/api/parents`.
- **Roles used:** ADMIN; ADMIN, TEACHER; PARENT.
- **Rules:** Links control parent access.
- **Tables:** guardians, guardian_students.
- **Depends on:** student.
- **Status:** Working.

### Classrooms (`classroom`)

- **Purpose:** Classes.
- **Functionality:** Manage classroom names, grade levels, capacities, and optional homeroom teachers. Classroom assignments connect students to timetables, grade-level fees, and classroom workflows.
- **Endpoints:** 5 under `/api/classrooms`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** No homeroom history.
- **Tables:** class_rooms.
- **Depends on:** teacher.
- **Status:** Working.

### Subjects (`subject`)

- **Purpose:** Subject catalogue.
- **Functionality:** Manage subject names, codes, and credit values. Subject responses include assigned teachers. Students can list subjects they have yet to enroll in for the current term.
- **Endpoints:** 6 under `/api/subjects`.
- **Roles used:** ADMIN; STUDENT; Any signed-in.
- **Rules:** Code unique.
- **Tables:** subjects.
- **Depends on:** teacher, enrollment.
- **Status:** Working.

### Academic terms (`term`)

- **Purpose:** Academic terms.
- **Functionality:** Administrators manage names and date ranges, choose the current term, and open or close registration. Activating a term clears the previous term's current flag.
- **Endpoints:** 9 under `/api/terms`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** End after start; one current term enforced in code only (H11).
- **Tables:** terms.
- **Depends on:** —.
- **Status:** Working; no academic years or closure.

### Enrollment (`enrollment`)

- **Purpose:** Student–subject–term records.
- **Functionality:** Records link students, subjects, and terms with `ACTIVE`, `COMPLETED`, or `DROPPED` status. Administrators manage enrollment records. Active students can self-enroll while current-term registration is open. A student can enroll in each subject once per term and take it again in a later term. Historical enrollments remain editable after graduation.
- **Endpoints:** 6 under `/api/enrollments`.
- **Roles used:** ADMIN; STUDENT; Any signed-in.
- **Rules:** ACTIVE, COMPLETED, DROPPED; unique per student, subject, term.
- **Tables:** enrollments.
- **Depends on:** student, subject, term.
- **Status:** Working.

### Timetables (`timetable`)

- **Purpose:** Weekly schedule.
- **Functionality:** Administrators manage recurring slots with weekday, start time, end time, room label, classroom, subject, and teacher. Schedules can be retrieved by teacher or classroom. The service validates time order and teacher qualifications and checks for overlapping slots for the same teacher or classroom.
- **Endpoints:** 7 under `/api/timetables`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Overlap checked in code; room not checked (H8, H9).
- **Tables:** timetables.
- **Depends on:** classroom, subject, teacher.
- **Status:** Partial.

### Holidays (`holiday`)

- **Purpose:** Non-school days.
- **Functionality:** Administrators manage named holiday date ranges with optional descriptions.
- **Endpoints:** 5 under `/api/holidays`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** End not before start; not used by other modules.
- **Tables:** holidays.
- **Depends on:** —.
- **Status:** Working, standalone.

### Exam periods (`examperiod`)

- **Purpose:** Exam windows.
- **Functionality:** Administrators manage named exam periods by term and exam type. Date ranges must fit within the term. Lists can be filtered by term.
- **Endpoints:** 5 under `/api/exam-periods`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** Must fit inside term.
- **Tables:** exam_periods.
- **Depends on:** term.
- **Status:** Working; no exam sessions.

### Subject attendance (`attendance`)

- **Purpose:** Per-subject attendance.
- **Functionality:** Teachers and administrators record attendance against student enrollments, individually or in bulk. Statuses are `PRESENT`, `ABSENT`, `LATE`, and `EXCUSED`. Each bulk request covers one subject and date. Teacher writes are checked against assigned subjects.
- **Endpoints:** 6 under `/api/attendances`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN.
- **Rules:** PRESENT, ABSENT, LATE, EXCUSED; unique per enrollment and date.
- **Tables:** attendances.
- **Depends on:** enrollment.
- **Status:** Working; validation gaps (C2, M4).

### Leave requests (`leave`)

- **Purpose:** Leave workflow.
- **Functionality:** Students and teachers can submit a date range and reason, view their request history, and cancel their own pending requests. Administrators review requests, and homeroom teachers can approve or reject requests for students in their classroom. Decisions can include a review note and trigger an in-app notification.
- **Endpoints:** 6 under `/api/leave-requests`.
- **Roles used:** STUDENT, TEACHER; ADMIN, TEACHER.
- **Rules:** Only PENDING can change.
- **Tables:** leave_requests.
- **Depends on:** student, teacher, notification.
- **Status:** Working.

### Absence excuses (`absence`)

- **Purpose:** Parent excuses.
- **Functionality:** Parents can request an excuse for a linked child for dates up through today and track the decision. Administrators and the child's homeroom teacher can review pending requests. Approval changes existing `ABSENT` records in the selected range to `EXCUSED` and records how many entries changed. On submission, the homeroom teacher can receive an in-app notification. The parent receives the decision in-app.
- **Endpoints:** 5 under `/api/absence-excuses`.
- **Roles used:** PARENT; ADMIN, TEACHER.
- **Rules:** Approval records how many rows changed.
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
- **Status:** Working; race condition (H10).

### Grades (`grade`)

- **Purpose:** Scores.
- **Functionality:** Teachers and administrators enter and update scores for quizzes, assignments, midterms, and finals. Bulk entry covers one subject, exam type, and date. Numeric scores map to A, B, C, D, or F using cutoffs of 90, 80, 70, and 60. New grades can trigger a student email and in-app notifications for the student and linked guardians.
- **Endpoints:** 6 under `/api/grades`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN.
- **Rules:** A ≥90, B ≥80, C ≥70, D ≥60, else F (hard-coded).
- **Tables:** grades.
- **Depends on:** enrollment, notification.
- **Status:** Working; authorization flaw (C1).

### Assignments and submissions (`assignment`)

- **Purpose:** Homework.
- **Functionality:** Administrators and eligible teachers create and update assignments with subject, teacher, title, description, and due date. Student lists are based on active enrollments, and teacher lists are based on assigned subjects. Administrators can delete assignments. Students can submit text once per assignment. The API records the submission time and marks it `ON_TIME` or `LATE`. Administrators and teachers of the subject can list submissions.
- **Endpoints:** 7 under `/api/assignments`.
- **Roles used:** ADMIN, TEACHER; Any signed-in; ADMIN; STUDENT.
- **Rules:** One submission per student; LATE after due date.
- **Tables:** assignments, submissions.
- **Depends on:** subject, teacher, enrollment.
- **Status:** Working; flaws C3, H2.

### Reports and report cards (`report`)

- **Purpose:** Analytics and PDF.
- **Functionality:** Grade counts and average scores per subject for a selected classroom, plus attendance rates by classroom over a selected date range. Students download their own report card for a selected term. Teachers and administrators can request a report card by student ID. The PDF includes subjects, exam types and dates, scores, subject averages, and an overall average.
- **Endpoints:** 2 under `/api/reports`.
- **Roles used:** ADMIN.
- **Rules:** Simple mean, 2 decimals; rate counts PRESENT only.
- **Tables:** (reads grades, attendances, enrollments).
- **Depends on:** grade, attendance, term.
- **Status:** Working; history caveat (M12).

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
- **Functionality:** Each conversation is about a specific student. Parents can look up and contact their child's homeroom teacher or teachers scheduled for the child's classroom. Eligible teachers can start a conversation with a linked guardian. Participants can send replies, view paginated messages, see unread counts, and mark conversations as read. Administrators have read access. New messages can notify the other participant in-app.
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
- **Rules:** Graduates become GRADUATED and leave classroom; notifications after commit.
- **Tables:** students.
- **Depends on:** classroom, notification.
- **Status:** Working; not idempotent (M15).

### Fee structures (`feestructure`)

- **Purpose:** Fee definitions.
- **Functionality:** Administrators maintain fee descriptions and amounts by grade level and term. A daily job creates missing invoices for students in matching grade levels for the current term. Generated invoices are due at the end of the term.
- **Endpoints:** 5 under `/api/fee-structures`.
- **Roles used:** ADMIN.
- **Rules:** Daily job creates missing invoices for current term.
- **Tables:** fee_structures.
- **Depends on:** term.
- **Status:** Working.

### Invoices and payments (`invoice`)

- **Purpose:** Billing.
- **Functionality:** Administrators can also create and edit individual invoices. A daily job marks unpaid or partially paid invoices overdue after their due date and notifies students and linked guardians in-app. Invoices with recorded payments are protected from deletion. Administrators record payments received by cash, bank transfer, or card. Partial payments are supported, overpayments are rejected, and recorded payments update the invoice status. Students and parents can view payment history for their own or linked-child invoices.
- **Endpoints:** 7 under `/api/invoices`.
- **Roles used:** ADMIN; Any signed-in.
- **Rules:** UNPAID, PARTIALLY_PAID, PAID, OVERDUE, CANCELLED.
- **Tables:** invoices, payments.
- **Depends on:** student, feestructure, notification.
- **Status:** Working; integrity flaws (C4, C5, M8–M10).

### Admin dashboard (`dashboard`)

- **Purpose:** Admin overview.
- **Functionality:** Active student count, teacher and classroom totals, active enrollments this term, overdue invoice count and total face value, and the current week's attendance rate.
- **Endpoints:** 1 under `/api/admin`.
- **Roles used:** ADMIN.
- **Rules:** Overdue total is invoice face value, payments not subtracted.
- **Tables:** (reads many).
- **Depends on:** invoice, attendance, enrollment.
- **Status:** Working.

### Notifications and email (`notification`)

- **Purpose:** Inbox and email.
- **Functionality:** Personal notifications with read status. Users can mark their own notifications as read. Events include grades, overdue invoices, leave decisions, announcements, absence excuses, promotions, graduations, and new messages.
- **Endpoints:** 2 under `/api/notifications`.
- **Roles used:** Any signed-in.
- **Rules:** Created by events and services; async listeners.
- **Tables:** in_app_notifications.
- **Depends on:** all publishers.
- **Status:** Working; no retry, preferences or unread count.

## 7. Roles and permissions matrix

Number of operations in each module that the role may call at role level. Record-level limits apply on top (section 8).

| Module | ADMIN | TEACHER | STUDENT | PARENT |
| --- | --- | --- | --- | --- |
| Authentication | 5/5 | 5/5 | 5/5 | 5/5 |
| User accounts | 4/4 | 1/4 | 1/4 | 1/4 |
| Students | 6/9 | 3/9 | 4/9 | 1/9 |
| Teachers | 6/8 | 4/8 | 2/8 | 2/8 |
| Guardians and parents | 6/7 | 2/7 | 0/7 | 1/7 |
| Classrooms | 5/5 | 2/5 | 2/5 | 2/5 |
| Subjects | 5/6 | 2/6 | 3/6 | 2/6 |
| Academic terms | 9/9 | 3/9 | 3/9 | 3/9 |
| Enrollment | 5/6 | 2/6 | 3/6 | 2/6 |
| Timetables | 7/7 | 4/7 | 4/7 | 4/7 |
| Holidays | 5/5 | 2/5 | 2/5 | 2/5 |
| Exam periods | 5/5 | 2/5 | 2/5 | 2/5 |
| Subject attendance | 6/6 | 5/6 | 2/6 | 2/6 |
| Leave requests | 3/6 | 6/6 | 3/6 | 0/6 |
| Absence excuses | 3/5 | 3/5 | 0/5 | 2/5 |
| Check-in and check-out | 1/4 | 3/4 | 3/4 | 0/4 |
| Grades | 6/6 | 5/6 | 2/6 | 2/6 |
| Assignments and submissions | 6/7 | 5/7 | 3/7 | 2/7 |
| Reports and report cards | 2/2 | 0/2 | 0/2 | 0/2 |
| Announcements | 6/6 | 5/6 | 2/6 | 2/6 |
| Parent–teacher messaging | 2/6 | 5/6 | 0/6 | 6/6 |
| Year-end rollover | 2/2 | 0/2 | 0/2 | 0/2 |
| Fee structures | 5/5 | 0/5 | 0/5 | 0/5 |
| Invoices and payments | 7/7 | 3/7 | 3/7 | 3/7 |
| Admin dashboard | 1/1 | 0/1 | 0/1 | 0/1 |
| Notifications and email | 2/2 | 2/2 | 2/2 | 2/2 |

Counts include public and any-signed-in operations.

## 8. Business rules and workflows

**Record-level access**

| Data | Student | Parent | Teacher | Admin |
| --- | --- | --- | --- | --- |
| Profile, enrollment, attendance, grades (read) | Own | Linked children | All (gap M13) | All |
| Invoices and payments (read) | Own | Linked children | All (**defect H1**) | All |
| Grades, attendance (write) | — | — | Subjects taught (**defects C1, C2**) | All |
| Assignments (write) | — | — | Intended own only (**defect C3**) | All |
| Leave and excuse review | — | — | Homeroom students | All |
| Conversations | — | Own | Own | Read all |
| Announcements | Visible feed | Visible feed | Write to homeroom class | All |

**Workflows**

- Leave: `PENDING → APPROVED | REJECTED | CANCELLED`.
- Absence excuse: `PENDING → APPROVED | REJECTED`; approval changes `ABSENT` to `EXCUSED`.
- Enrollment: `ACTIVE`, `COMPLETED`, `DROPPED`; transitions are not restricted.
- Invoice: `UNPAID → PARTIALLY_PAID → PAID`; the daily job sets `OVERDUE`.
- Rollover: preview, then execute; capacity checked; held-back students stay.
- Letter grades: A ≥90, B ≥80, C ≥70, D ≥60, else F.

## 9. API endpoint inventory

Generated from the live OpenAPI document and the role annotations in source. All paths except the four public authentication routes require `Authorization: Bearer <access token>`.

- Successful operations return HTTP 200. Errors use `{status, error, message, errors?}`.
- Paged lists take `page` (1-based, default 1) and `size` (default 10, **no maximum**) and return `{data, metadata}`.
- Field validation uses Jakarta Bean Validation; many text fields have no length limit (defect M2).

### Authentication

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/auth/login` | Issue access and refresh tokens; disabled users rejected | Public | LoginRequest {email, password} | TokenResponse |
| POST | `/api/auth/refresh` | Rotate token pair (not atomic, audit H3/H4) | Public | RefreshRequest {refreshToken} | TokenResponse |
| POST | `/api/auth/logout` | Revoke the submitted refresh token | Any signed-in | RefreshRequest {refreshToken} | Empty body |
| POST | `/api/auth/forgot-password` | Email a reset token; same body for unknown email (see audit M17) | Public | ForgotPasswordRequest {email} | Empty body |
| POST | `/api/auth/reset-password` | Set new password (min 8) with token | Public | ResetPasswordRequest {token, newPassword} | Empty body |

### User accounts

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/users/teacher-accounts` | Create login for a teacher profile; one per profile | ADMIN | CreateTeacherAccountRequest {teacherId, password} | UserAccountResponse |
| POST | `/api/users/student-accounts` | Create login for a student profile; one per profile | ADMIN | CreateStudentAccountRequest {studentId, password} | UserAccountResponse |
| POST | `/api/users/guardian-accounts` | Create PARENT login for a guardian; one per profile | ADMIN | CreateGuardianAccountRequest {guardianId, password} | UserAccountResponse |
| PATCH | `/api/users/me/password` | Change own password; current password required | Any signed-in | ChangePasswordRequest {currentPassword, newPassword} | Empty body |

### Students

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/students` | Create student | ADMIN | StudentRequest {firstName, lastName, email, dateOfBirth?, phoneNumber?, classRoomId?} | StudentResponse |
| GET | `/api/students/me` | Student dashboard | STUDENT | — | StudentMeResponse |
| GET | `/api/students/me/report-card` | Own report card for a term | STUDENT | termId | PDF file |
| PATCH | `/api/students/me` | Update own phone number | STUDENT | UpdateOwnPhoneNumberRequest {phoneNumber?} | StudentResponse |
| GET | `/api/students/{id}` | View student; students self only, parents linked children only | Any signed-in | — | StudentResponse |
| GET | `/api/students/{id}/report-card` | Report card of any student (not classroom-scoped) | ADMIN, TEACHER | termId | PDF file |
| GET | `/api/students` | Student directory; status defaults to ACTIVE | ADMIN, TEACHER | status?; page?; size? | Page<StudentResponse> |
| PUT | `/api/students/{id}` | Replace student | ADMIN | StudentRequest {firstName, lastName, email, dateOfBirth?, phoneNumber?, classRoomId?} | StudentResponse |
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
| PATCH | `/api/terms/{id}/activate` | Make current; clears previous current flag | ADMIN | — | TermResponse |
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

### Timetables

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/timetables` | Create slot; end after start, teacher qualified, no teacher or classroom overlap | ADMIN | TimetableRequest {title, dayOfWeek, startTime, endTime, room?, classRoomId?, subjectId?, teacherId?} | TimetableResponse |
| GET | `/api/timetables/{id}` | View one timetable slot | Any signed-in | — | TimetableResponse |
| GET | `/api/timetables` | List timetable slots | Any signed-in | page?; size? | Page<TimetableResponse> |
| GET | `/api/timetables/teacher/{teacherId}` | Weekly slots for a teacher | Any signed-in | — | TimetableResponse[] |
| GET | `/api/timetables/classroom/{classRoomId}` | Weekly slots for a classroom | Any signed-in | — | TimetableResponse[] |
| PUT | `/api/timetables/{id}` | Replace timetable slot | ADMIN | TimetableRequest {title, dayOfWeek, startTime, endTime, room?, classRoomId?, subjectId?, teacherId?} | TimetableResponse |
| DELETE | `/api/timetables/{id}` | Delete timetable slot (hard delete) | ADMIN | — | Empty body |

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
| POST | `/api/attendances` | Record one; teacher must teach the subject; unique per enrollment and date | ADMIN, TEACHER | AttendanceRequest {enrollmentId, attendanceDate, status} | AttendanceResponse |
| POST | `/api/attendances/bulk` | Record many for one subject and date | ADMIN, TEACHER | BulkAttendanceRequest {attendanceDate, entries} | AttendanceResponse[] |
| GET | `/api/attendances/{id}` | View one attendance record | Any signed-in | — | AttendanceResponse |
| GET | `/api/attendances` | List; students and parents scoped | Any signed-in | page?; size? | Page<AttendanceResponse> |
| PUT | `/api/attendances/{id}` | Replace attendance record | ADMIN, TEACHER | AttendanceRequest {enrollmentId, attendanceDate, status} | AttendanceResponse |
| DELETE | `/api/attendances/{id}` | Delete attendance record (hard delete) | ADMIN | — | Empty body |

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
| POST | `/api/grades` | Enter score 0–100; teacher must teach subject; notifies | ADMIN, TEACHER | GradeRequest {enrollmentId, examType, score, examDate} | GradeResponse |
| POST | `/api/grades/bulk` | Enter many for one subject, exam type and date | ADMIN, TEACHER | BulkGradeRequest {examType, examDate, entries} | GradeResponse[] |
| GET | `/api/grades/{id}` | View one grade | Any signed-in | — | GradeResponse |
| GET | `/api/grades` | List; students and parents scoped | Any signed-in | page?; size? | Page<GradeResponse> |
| PUT | `/api/grades/{id}` | Replace grade | ADMIN, TEACHER | GradeRequest {enrollmentId, examType, score, examDate} | GradeResponse |
| DELETE | `/api/grades/{id}` | Delete grade (hard delete) | ADMIN | — | Empty body |

### Assignments and submissions

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/assignments` | Create assignment | ADMIN, TEACHER | AssignmentRequest {subjectId, teacherId, title, description?, dueDate} | AssignmentResponse |
| GET | `/api/assignments/{id}` | View any assignment (no ownership scoping) | Any signed-in | — | AssignmentResponse |
| GET | `/api/assignments` | List; students by active enrollment, teachers by subject | Any signed-in | page?; size? | Page<AssignmentResponse> |
| PUT | `/api/assignments/{id}` | Replace assignment | ADMIN, TEACHER | AssignmentRequest {subjectId, teacherId, title, description?, dueDate} | AssignmentResponse |
| DELETE | `/api/assignments/{id}` | Delete assignment (hard delete) | ADMIN | — | Empty body |
| POST | `/api/assignments/{assignmentId}/submissions` | Submit text once; marked ON_TIME or LATE | STUDENT | SubmissionRequest {content} | SubmissionResponse |
| GET | `/api/assignments/{assignmentId}/submissions` | List submissions; teacher must teach subject (unpaged) | ADMIN, TEACHER | — | SubmissionResponse[] |

### Reports and report cards

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/reports/class-performance` | Average score and count per subject | ADMIN | classroomId | ClassPerformanceResponse |
| GET | `/api/reports/attendance-summary` | Attendance rate per classroom for a date range | ADMIN | from; to | AttendanceSummaryResponse |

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
| POST | `/api/rollover/execute` | Apply plan in one transaction; rejects capacity issues | ADMIN | RolloverRequest {mappings, graduatingClassRoomIds, heldBackStudentIds} | RolloverResponse |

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
| GET | `/api/invoices/{id}` | View; same scoping gap for teachers | Any signed-in | — | InvoiceResponse |
| GET | `/api/invoices` | List; students and parents scoped, teachers unscoped (audit H1) | Any signed-in | page?; size? | Page<InvoiceResponse> |
| PUT | `/api/invoices/{id}` | Replace invoice | ADMIN | InvoiceRequest {studentId, description, amount, dueDate} | InvoiceResponse |
| DELETE | `/api/invoices/{id}` | Delete only if no payments | ADMIN | — | Empty body |
| POST | `/api/invoices/{invoiceId}/payments` | Record cash, transfer or card; rejects CANCELLED and overpayment (not concurrency-safe) | ADMIN | PaymentRequest {amount, paidDate, method} | PaymentResponse |
| GET | `/api/invoices/{invoiceId}/payments` | Payment history (unpaged); teachers unscoped | Any signed-in | — | PaymentResponse[] |

### Admin dashboard

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/admin/dashboard` | School-wide counts | ADMIN | — | AdminDashboardResponse |

### Notifications and email

| Method | Path | Purpose and rules | Roles | Input (`?` = optional) | Returns |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/notifications` | Own notifications, newest first | Any signed-in | page?; size? | Page<NotificationResponse> |
| PATCH | `/api/notifications/{id}/read` | Mark own notification read | Any signed-in | — | NotificationResponse |

## 10. Database schema overview

| Table | Columns |
| --- | --- |
| `absence_excuses` | id, student_id, guardian_id, start_date, end_date, reason, status, reviewer_user_id, review_note, excused_attendance_count, created_at, decided_at |
| `announcements` | id, title, body, audience, class_room_id, author_user_id, author_role, pinned, created_at, updated_at |
| `assignments` | id, subject_id, teacher_id, title, description, due_date |
| `attendances` | id, enrollment_id, attendance_date, status |
| `check_ins` | id, requester_role, student_id, teacher_id, check_in_time, check_in_ip_address, check_out_time, check_out_ip_address |
| `class_rooms` | id, name, grade_level, capacity, teacher_id |
| `conversations` | id, student_id, guardian_id, teacher_id, subject, created_at, last_message_at, guardian_last_read_at, teacher_last_read_at |
| `enrollments` | id, student_id, subject_id, enrolled_date, status, term_id |
| `exam_periods` | id, term_id, exam_type, name, start_date, end_date |
| `fee_structures` | id, grade_level, term_id, description, amount |
| `grades` | id, enrollment_id, exam_type, score, exam_date |
| `guardian_students` | guardian_id, student_id |
| `guardians` | id, first_name, last_name, email, phone_number, user_id |
| `holidays` | id, name, start_date, end_date, description |
| `in_app_notifications` | id, recipient_id, type, message, read, created_at |
| `invoices` | id, student_id, description, amount, due_date, status, fee_structure_id |
| `leave_requests` | id, requester_role, student_id, teacher_id, start_date, end_date, reason, status, reviewer_user_id, review_note, created_at, decided_at |
| `messages` | id, conversation_id, sender_role, sender_user_id, body, sent_at |
| `payments` | id, invoice_id, amount, paid_date, method |
| `students` | id, first_name, last_name, email, date_of_birth, phone_number, class_room_id, user_id, status |
| `subjects` | id, name, code, credits |
| `submissions` | id, assignment_id, student_id, content, submitted_at, status |
| `teacher_subjects` | teacher_id, subject_id |
| `teachers` | id, first_name, last_name, email, phone_number, user_id |
| `terms` | id, name, start_date, end_date, is_current, registration_open |
| `timetables` | id, title, day_of_week, start_time, end_time, room, class_room_id, subject_id, teacher_id |
| `users` | id, email, password_hash, role, enabled, created_at |

Unique rules: user, teacher, student and guardian email; subject code; profile `user_id`; (student, subject, term) on enrollments; (enrollment, date) on attendance; (assignment, student) on submissions. Check constraints exist only on leave requests, check-ins and announcements. Messages cascade with their conversation; classroom announcements cascade with their classroom. Diagram source: [schema.dbml](schema.dbml).

## 11. Flyway migration inventory

46 migrations; all applied to an empty PostgreSQL 16 database on 30 November 2026.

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

V2, V4, V6, V9, V10, V14 and V17 insert sample data. Do not edit applied migrations; add V47 onward.

## 12. Redis usage

| Key | Value | TTL | Purpose |
| --- | --- | --- | --- |
| `refresh_token:<hash>` | user ID | 7 days | Active refresh tokens |
| `password_reset_token:<hash>` | user ID | 15 minutes | Pending password resets |

No caching or rate limiting. No explicit handling for a Redis outage. Local Redis has no password.

## 13. Scheduled jobs

| Job | Schedule (server time zone) | Behaviour | Failure and duplication |
| --- | --- | --- | --- |
| `OverdueInvoiceScheduler` | 01:00 daily | Marks past-due `UNPAID`/`PARTIALLY_PAID` invoices `OVERDUE`, notifies student and guardians | No lock or transaction; partial payment can re-trigger |
| `FeeInvoiceGenerationScheduler` | 02:00 daily | Creates missing invoices for the current term | Check-then-insert; no database uniqueness |

## 14. Authentication and security

- Stateless bearer JWT (HMAC). CSRF is disabled, appropriate because no cookies authenticate requests.
- BCrypt password hashing. Refresh and reset tokens stored only as hashes.
- Public: four auth routes plus Swagger and OpenAPI. `/api/users/**` is ADMIN except `/api/users/me/**`.
- Admin account created at startup from `admin.seed.*` if absent.
- No CORS configuration, rate limiting, account suspension or session management.
- Open defects: C1–C3, H1–H7, L1, L2 in [docs/AUDIT.md](docs/AUDIT.md).

## 15. File storage and PDF generation

No file uploads or storage. Report cards are generated in memory with OpenPDF using Helvetica; Khmer text is not supported.

## 16. Error handling and validation

`GlobalExceptionHandler` maps domain exceptions, authentication, access denial and bean validation. A catch-all returns 500 **without logging**. Malformed requests and database constraint violations currently fall into that catch-all (M1, M2). Filter-level 401 and 403 responses come from `RestAuthenticationEntryPoint` and `RestAccessDeniedHandler`.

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

Application properties (secrets go in the ignored `application-local.properties`):

| Property | Purpose | Default |
| --- | --- | --- |
| `spring.datasource.url`, `.username`, `.password` | Database | none, required |
| `jwt.secret` | Signing key, at least 256 bits | none, required |
| `admin.seed.email`, `admin.seed.password` | First administrator | none, required |
| `jwt.access-token-expiration-ms` | Access lifetime | 900000 |
| `jwt.refresh-token-expiration-ms` | Refresh lifetime | 604800000 |
| `password-reset.token-expiration-ms` | Reset lifetime | 900000 |
| `spring.data.redis.host`, `.port` | Redis | localhost, 6379 |
| `spring.mail.host`, `.port` | SMTP | localhost, 1025 |
| `app.mail.from-address` | Sender | no-reply@school.local |
| `app.checkin.allowed-networks` | Allowed CIDR blocks | loopback only |

## 18. Local development instructions

```bash
# first time only: these overwrite existing files
cp .env.example .env
cp src/main/resources/application-local.properties.example src/main/resources/application-local.properties
# edit both; match the database port to DB_PORT
docker compose up -d
./mvnw spring-boot:run
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html` · OpenAPI: `/v3/api-docs` · Mailpit: `http://localhost:8025`

## 19. Docker configuration

Compose runs PostgreSQL 16, Redis 7 (both with health checks and volumes) and Mailpit (`latest` tag). Ports are published on all host interfaces. There is no application Dockerfile or production Compose file.

## 20. Testing and verified results

| Item | Status on 30 November 2026 |
| --- | --- |
| Maven compile | Not run (dependencies unavailable) |
| Unit and integration tests | Not run |
| Tests present | 331 test methods in 41 files; 13 methods in 5 classes need Docker |
| Older reports in `target/` (23 October) | 283 tests, 0 failures; stale |
| Application start on clean database | Passed (IDE-compiled classes, Java 21) |
| Defect probes against running app | 34 run, 33 reproduced |
| Coverage | Not measured; JaCoCo not configured |

Baseline command (Docker running):

```bash
./mvnw -Dmaven.repo.local="$PWD/.m2-local" -Dmaven.test.failure.ignore=true clean test
```

## 21. Performance improvements

None made yet. Candidates (not measured): missing foreign-key indexes, unbounded page size, per-row queries in several jobs and dashboards.

## 22. Implementation changelog

| Date | Change |
| --- | --- |
| 30 Nov 2026 | Audit only. Added `docs/AUDIT.md`, rebuilt this summary, ignored `.m2-local/`. No source, test, migration or API change. No breaking changes. |
| Earlier | Previous summary reviewed `main` at `26a647b` (same source as current `development`; only the summary differed). |

## 23. Known limitations

Single school; server time zone; hard-coded grading scale; text-only submissions; no history of classroom membership; reports reflect current classrooms; email not retried; Helvetica-only PDF. Open defects are listed with severity in [docs/AUDIT.md](docs/AUDIT.md).

## 24. Manual setup requirements

- Create `.env` and `application-local.properties` with your own values.
- Generate a long random `jwt.secret`; change the seeded admin password.
- Set `app.checkin.allowed-networks` to the school's real network.
- Configure real SMTP outside local development.
- No credential rotation is indicated by the Git history check performed.

## 25. Remaining improvements

- [ ] Phase 1: baseline, then defects C1–C5, H1–H12, M1–M18
- [ ] Phase 2: academic years, admission and lifecycle, timetable, exams, grading workflow, history
- [ ] Phase 3: attendance corrections and reports; adjustments, reversals, receipts, financial reports
- [ ] Phase 4: audit log, settings, bulk operations, assignments, notifications, dashboards
- [ ] Phase 5: architecture, security, database, Redis, jobs, tests, Docker, CI, observability
- [ ] Phase 6: Swagger, Postman, demo data, README, diagrams, ERD

## 26. Intentionally excluded features

Frontend, microservices, message brokers, Elasticsearch, Kubernetes, event sourcing, real payment gateways, multi-tenancy, biometrics, GPS tracking, video and social features, payroll, transport and library systems: outside the scope of a single-school modular monolith.

## 27. Portfolio demonstration instructions

Not portfolio-ready until the Critical and High findings are fixed. Then: sign in as the seeded admin → create and activate a term → assign subjects and create accounts → enroll students → build a timetable → record attendance and grades → download a report card → issue an invoice and record payments → show dashboards and reports.

Related: [Audit](docs/AUDIT.md) · [Postman collection](postman/school-management-system.postman_collection.json) (154 requests, covering all 141 operations) · [Check-in details](docs/CHECKIN_CHECKOUT.md) · [Fees and payments](docs/FEE_AND_PAYMENT.md) · [Email](docs/EMAIL.md) · [Role planning note](docs/ROLE_AUTH.md)
