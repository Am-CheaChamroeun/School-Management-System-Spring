# Backend Audit — 30 November 2026

Branch `development`, commit `bc61fb1`. No application source, test, migration or build file was changed during this audit.

## 1. How this was verified

| Check | Result |
| --- | --- |
| Compile with Maven | **Not run.** Maven Central returned HTTP 403 in the audit environment, and access to the local Maven cache was declined. |
| Automated tests | **Not run.** JUnit, Mockito, Testcontainers and Spring Test were unavailable. |
| Runtime | The application was started from the IDE-compiled classes in `target/classes` (one class file present for each of the 327 source files, none older than its source) with the libraries inside the 23 October jar, on Java 21, PostgreSQL 16 and Redis 7. This was a throwaway database and a stand-in SMTP server. `application-local.properties` was not copied or used. |
| Flyway on a clean database | 46 of 46 migrations applied; Hibernate `validate` passed. |
| Upgrade from an existing database | Not tested. |
| API surface | 141 operations in the live OpenAPI document, matching 141 route mappings in 29 controllers. The Postman collection (154 requests) covers all of them. |
| Database | 27 application tables. |
| Tests in source | 331 `@Test`/`@ParameterizedTest` methods in 41 files; 13 of them are in 5 classes that need Docker. |
| Previous test reports in `target/` | Dated 23 October: 33 classes, 283 tests, 0 failures. They predate part of the current test code and are **not** a current baseline. The earlier "327 passing" figure is unverified. |
| Secrets in Git | No `.env` or local properties file found in any commit's added files; only the `.example` files. This was a filename and keyword search, not a dedicated secret scanner. |

Evidence labels below: **R** = reproduced against the running application. **C** = found by reading code, not reproduced.

## 2. Findings

Severity: **Critical** = money or records can be corrupted or crossed between users. **High** = security or integrity failure with realistic impact. **Medium** = wrong behaviour in narrower cases. **Low** = quality or hardening.

### Critical

| ID | Finding | Evidence | Proposed fix |
| --- | --- | --- | --- |
| C1 | Any teacher can overwrite another teacher's grade by sending `PUT /api/grades/{id}` with an enrollment in their own subject. Only the *new* enrollment is checked. | R | Authorize the stored record first; forbid moving a grade to another enrollment. |
| C2 | The same flaw exists for attendance (`PUT /api/attendances/{id}`). | R | Same as C1. |
| C3 | Any teacher can take over another teacher's assignment by naming themselves in the update. | R | Check ownership of the stored assignment. |
| C4 | Parallel payments overpay an invoice: 8 simultaneous payments of 100 recorded up to **400** on a 100 invoice. | R | Lock the invoice row (`PESSIMISTIC_WRITE`) inside one transaction; add an idempotency key. |
| C5 | An invoice with payments can be edited to a lower amount and moved to a different student. | R | Freeze student and amount once paid; use adjustment records. |

### High

| ID | Finding | Evidence | Proposed fix |
| --- | --- | --- | --- |
| H1 | Teachers can read all invoices and payment history. Scoping only restricts students and parents. | R | Restrict finance reads to admin, the student, and linked parents. |
| H2 | A student can submit to an assignment for a subject they are not enrolled in. | R | Require an active enrollment. |
| H3 | One refresh token used 10 times in parallel succeeded 8 times. | R | Consume atomically (`GETDEL`). |
| H4 | Tokens have no unique ID. A refresh in the same second returns the identical token, and it stays reusable. | R | Add a `jti` claim. |
| H5 | Changing a password does not revoke refresh tokens. Reset does not either (C). | R | Keep a per-user session index and revoke all. |
| H6 | A user with `enabled=false` keeps access and can still refresh. No endpoint disables accounts today. | R | Check `enabled` in the JWT filter and in refresh. |
| H7 | No throttling: 40 wrong passwords in a row were all answered 401. Forgot-password has none either (C). | R | Redis counters with expiry. |
| H8 | Two classes can be booked into the same room at the same time. | R | Validate room overlap; add a database exclusion constraint. |
| H9 | Parallel timetable creation saved up to 3 identical slots for one teacher. | R | Database exclusion constraints. |
| H10 | Parallel check-ins created up to 8 open sessions for one student. | R | Partial unique index on open sessions. |
| H11 | Parallel term activation left 4 current terms, after which `GET /api/terms/current` returned 500. | R | Partial unique index on `is_current`; transactional activation. |
| H12 | Unexpected errors are returned as a generic 500 and **never logged**. The application source has no logger at all. | C | Log with a correlation ID. |

### Medium

| ID | Finding | Evidence |
| --- | --- | --- |
| M1 | Client errors return 500: malformed JSON, `page=0`, non-numeric ID, unknown route, wrong method, missing parameter. | R |
| M2 | Constraint violations return 500: duplicate email, duplicate attendance, deleting a referenced student, over-long text. | R |
| M3 | The same grade can be posted twice (no uniqueness rule). | R |
| M4 | Attendance is accepted for a future holiday outside the term. | R |
| M5 | Classroom capacity is not enforced when assigning students (only rollover checks it). | R |
| M6 | Payments accept a date 400 days ahead and 3-decimal amounts (silently rounded). | R |
| M7 | Page size is unbounded (`size=100000` accepted). | R |
| M8 | An overdue invoice that receives a partial payment becomes `PARTIALLY_PAID`; the nightly job marks it overdue again and re-notifies. | C |
| M9 | No unique constraint on (student, fee structure); concurrent or multi-instance job runs can duplicate invoices. Schedulers have no transaction or lock. | C |
| M10 | Invoice status `CANCELLED` exists, but no endpoint cancels an invoice. | C |
| M11 | Grade notification sends email first; an SMTP failure prevents the in-app notifications. No retry. | C |
| M12 | Class performance and attendance reports use students' *current* classroom, so rollover rewrites past results. No classroom history exists. | C |
| M13 | Teacher permissions are per subject, not per classroom: a teacher can grade any student enrolled in that subject. Teachers can also download any student's report card. | C |
| M14 | A guardian unlinked from a student keeps access to earlier conversations. | C |
| M15 | Rollover is not idempotent; executing the same plan twice can move students again. | C |
| M16 | A token for a deleted user logs a server stack trace. It correctly answers 401. | R (401) |
| M17 | Forgot-password sends email only for existing accounts, in the same request, so timing or a mail error can reveal which accounts exist. The reset token is checked and then deleted in separate steps. | C |
| M18 | Teachers can read every student's grades, attendance, enrollments and guardian records. A teacher who stops teaching a child keeps access to earlier conversations. | C |

### Low

| ID | Finding |
| --- | --- |
| L1 | Students and parents can read teachers' email and phone numbers (R). |
| L2 | Swagger and OpenAPI are public in every environment (R); there is no production profile. `spring.profiles.active=local` is hard-coded. |
| L3 | `spring.jpa.show-sql=true` and open-in-view are on. |
| L4 | Foreign keys used for filtering have no index (for example `invoices.student_id`, `payments.invoice_id`, `grades.enrollment_id`, `in_app_notifications.recipient_id`). Query plans were not measured. |
| L5 | No database `CHECK` constraints for amounts, score range, date ranges or status values; `enrollments.term_id` is nullable. |
| L6 | Per-row queries in the fee job, rollover warnings, attendance summary and teacher dashboard. Not measured. |
| L7 | Several lists have no stable sort order. |
| L8 | Report cards use Helvetica, which cannot render Khmer. Averages ignore exam type weighting. |
| L9 | Dates use the server's default time zone. |
| L10 | Attendance rate counts only `PRESENT`; `LATE` and `EXCUSED` count against it. The definition should be explicit. |
| L11 | Demo seed data lives in production migrations (V2, V4, V6, V9, V10, V14, V17). Applied migrations must not be edited. |
| L12 | No Dockerfile, CI workflow or Actuator. `.DS_Store` is tracked. `CLAUDE.md` still describes an empty skeleton and `NOTE.md` lists only part of the API. |
| L13 | The OpenAPI description is outdated. |
| L14 | Updating a grade sends no notification. A timetable slot's classroom, subject and teacher are optional in the database. |

## 3. Requirements gap analysis

| Area | Exists | Partial | Missing |
| --- | --- | --- | --- |
| Academic years and enrollment | Terms, enrollment, rollover | Student status (`ACTIVE`, `GRADUATED`) | Academic years, admission workflow, student numbers, emergency contacts, withdrawal/suspension, transfer and homeroom history |
| Scheduling | Weekly timetable, holidays | Teacher and classroom conflicts | Room conflicts, cancellation, substitutions, student schedule endpoint beyond dashboard |
| Exams and grading | Exam periods, grades, report card | Fixed letter scale | Exam sessions/rooms/invigilators, scales, weights, GPA, draft/publish/lock, history, transcripts |
| Attendance | Records, bulk entry, leave, excuses, check-in | Basic rates | Correction requests and history, thresholds, exports, calendar data, absence alerts |
| Assignments | Create, submit once, late flag | — | Draft/publish, resubmission, feedback, grading, attachments, materials, school calendar |
| Finance | Fee structures, invoices, partial payments, overdue job | `CANCELLED` status | Discounts, scholarships, installments, references, receipts, reversals, statements, reports, reminders |
| Accounts | Provisioning, password change/reset | `enabled` column | Suspend/reactivate, admin reset, sessions list and revocation, attempt tracking |
| School settings, bulk import/export, audit log | — | — | All |
| Notifications and dashboards | In-app inbox, mark one read, four dashboards | Parent dashboard | Categories, preferences, unread count, mark all, delivery retry, most requested metrics |
| Operations | Docker Compose for services | OpenAPI, Postman | Dockerfile, CI, health checks, metrics, correlation IDs, demo profile |

## 4. Recommended Phase 1 order

1. Run the baseline (see below).
2. C1–C3, H1, H2: authorization fixes with tests. (M13, M14 and M18 need a decision on how far teacher access should reach.)
3. C4, C5, M6, M8, M10: payment integrity.
4. H3–H7, M17: token and login hardening.
5. H12, M1, M2, M7: error handling and logging.
6. H8–H11, M3, M9, L4, L5: new migrations (V47 onward). Existing duplicate rows must be checked before adding constraints.

Behaviour changes to expect: some requests that succeed today will start returning 400, 403, 409 or 429, and teachers will lose access to finance endpoints.

## 5. Unblocking the baseline

Run once from the project folder, with Docker Desktop running so the integration tests can start:

```bash
./mvnw -Dmaven.repo.local="$PWD/.m2-local" -Dmaven.test.failure.ignore=true clean test
```

This records a real baseline in `target/surefire-reports` and puts the libraries in `.m2-local/` (ignored by Git), so later changes can be compiled and tested.
