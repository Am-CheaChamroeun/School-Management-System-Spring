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

### Found after the audit

| Item | Status | What changed | Regression tests |
| --- | --- | --- | --- |
| A chosen password over 72 bytes returned a server error | VERIFIED | Limit checked by `@FitsPasswordHash` wherever a password is chosen | InputLimitsApiTest |
| Over-long text reached the database before being refused | VERIFIED | Length limits on request fields | InputLimitsApiTest |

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

---

## 6. Resolution status

The findings above are kept as originally written. This section records what happened to each.

**Verification run (30 November 2026, build environment):** `mvn clean test`, Java 21 compiling for Java 17, PostgreSQL 16, Redis 7: **52 test classes, 430 tests, 0 failures, 0 errors, 0 skipped.** Packaging (`mvn verify`), the Docker image, Compose start-up and the CI workflow were **not** run. Re-run after Phase 2, which touched grading, reports and student lifecycle: **59 classes, 461 tests, 0 failures, 0 errors, 0 skipped.** Re-run after Phase 3, which touched attendance, invoices and payments: **63 classes, 480 tests, 0 failures, 0 errors, 0 skipped.**

Status meanings: **VERIFIED** = fixed and covered by a passing test. **FIXED** = changed, compiled, full suite passes, but no test proves this particular point. **BLOCKED** = needs something that was not available. **DEFERRED** = deliberately left, with the reason.

Package names are relative to the base package. Test names are methods in the listed class.

### Critical

| ID | Status | What changed | Main files | Migration | Regression tests | Remaining limitation |
| --- | --- | --- | --- | --- | --- | --- |
| C1 | VERIFIED | The stored grade is authorised first; a grade cannot move to another enrollment | `grade/GradeServiceImpl`, `common/security/TeacherRecordPolicy` | — | AccessScopeApiTest `c1_*` | — |
| C2 | VERIFIED | Same rule for attendance | `attendance/AttendanceServiceImpl` | — | AccessScopeApiTest `c2_*` | — |
| C3 | VERIFIED | Ownership of the stored assignment is checked | `assignment/AssignmentServiceImpl` | — | AccessScopeApiTest `c3_*` | — |
| C4 | VERIFIED | Invoice row is locked while paying; optional idempotency key; database check on paid amount | `invoice/PaymentServiceImpl`, `InvoiceRepository` | V47 | FinanceIntegrityApiTest `c4_*` | Old overpaid invoices are flagged `legacy_overpaid` for manual reversal |
| C5 | VERIFIED | Student and amount are frozen once money is recorded; adjustments and reversals correct mistakes | `invoice/InvoiceServiceImpl`, `InvoiceAdjustment`, `ReversalRequest` | V47 | FinanceIntegrityApiTest `c5_*` | — |

### High

| ID | Status | What changed | Main files | Migration | Regression tests | Remaining limitation |
| --- | --- | --- | --- | --- | --- | --- |
| H1 | VERIFIED | Finance reads limited to admin, the student and linked parents | `invoice/InvoiceAccessPolicy`, services | — | FinanceIntegrityApiTest `h1_*` | — |
| H2 | VERIFIED | Submission requires an active enrollment | `assignment/SubmissionServiceImpl` | — | AccessScopeApiTest `h2_*` | — |
| H3 | VERIFIED | Refresh token consumed atomically | `auth/RedisRefreshTokenStore`, `AuthServiceImpl` | — | AuthSecurityApiTest `h3_*` | Reuse of an old token is rejected but does not sign out the whole account |
| H4 | VERIFIED | Every token has a unique ID | `auth/JwtService` | — | AuthSecurityApiTest `h4_*` | — |
| H5 | VERIFIED | Password change or reset raises the token version and removes all sessions | `auth/*`, `user/UserAccountServiceImpl` | V49 | AuthSecurityApiTest `h5_*` | Everyone signed in before this release must sign in again |
| H6 | VERIFIED | `enabled` and token version checked on every request and on refresh | `auth/JwtAuthenticationFilter` | V49 | AuthSecurityApiTest `h6_*` | Suspension and reactivation endpoints were added in Phase 4 |
| H7 | VERIFIED | Redis counters on login, forgot and reset password; 429 with Retry-After | `auth/AuthThrottle` | — | AuthSecurityApiTest `h7_*` | Uses the socket address; behind a proxy all users share one address until forwarded headers are configured |
| H8 | VERIFIED | Room conflicts rejected in code and by database constraint | `timetable/TimetableServiceImpl` | V48 | ConcurrentBookingApiTest `h8_*` | Rooms are free text; old overlaps are flagged `conflict_exempt` |
| H9 | VERIFIED | Exclusion constraints per teacher and classroom | same | V48 | ConcurrentBookingApiTest `h8_h9_*`, `h9_*` | same |
| H10 | VERIFIED | Unique open check-in per person | `checkin/*` | V48 | ConcurrentBookingApiTest `h10_*` | — |
| H11 | VERIFIED | Single current term enforced; activation locked | `term/*` | V48 | ConcurrentBookingApiTest `h11_*` | — |
| H12 | VERIFIED | Unexpected errors logged with a request ID that is also returned | `common/exception/GlobalExceptionHandler`, `common/logging` | — | ApiErrorHandlingTest `h12_*` | — |

### Medium

| ID | Status | What changed | Main files | Migration | Regression tests | Remaining limitation |
| --- | --- | --- | --- | --- | --- | --- |
| M1 | VERIFIED | Bad requests answer 400, 404, 405 or 415 | `GlobalExceptionHandler` | — | ApiErrorHandlingTest `m1_*` | — |
| M2 | VERIFIED | Constraint violations answer 409 or 400; length limits on requests | `common/exception/DatabaseViolation`, DTOs | — | ApiErrorHandlingTest `m2_*` | — |
| M3 | VERIFIED | One grade per enrollment, exam type and date | `grade/*` | V48 | ConcurrentBookingApiTest `m3_*` | Old duplicates stay, flagged, and still count in averages |
| M4 | VERIFIED | Future, holiday and out-of-term attendance rejected | `attendance/AttendanceServiceImpl` | — | AttendanceDateApiTest `m4_*` | Existing invalid rows are untouched |
| M5 | VERIFIED | Capacity enforced under a classroom lock; cannot shrink below headcount | `student`, `classroom` services | — | YearEndApiTest `m5_*` | Classes already over capacity stay that way |
| M6 | VERIFIED | No future payment date; at most 2 decimals | `invoice/PaymentRequest`, service | V47 | FinanceIntegrityApiTest `m6_*` | — |
| M7 | VERIFIED | Page size 1–100 | `common/response/Paging` | — | ApiErrorHandlingTest `m7_*` | Breaking: larger sizes now answer 400 |
| M8 | VERIFIED | Partly paid overdue invoice stays overdue; notified once | `invoice/Invoice`, scheduler | V47 | FinanceIntegrityApiTest `m8_*` | — |
| M9 | VERIFIED | Job lock and unique index on generated invoices | `invoice/FeeInvoiceGenerationScheduler`, `common/scheduling/JobLocks` | V47 | FinanceIntegrityApiTest `m9_*` | A cancelled generated invoice still counts as billed |
| M10 | VERIFIED | Cancel endpoint; record kept | `invoice/InvoiceController` | V47 | FinanceIntegrityApiTest `m10_*` | — |
| M11 | VERIFIED | In-app notice first; email queued and retried | `notification/EmailOutbox*`, listeners | V50 | EmailDeliveryApiTest `m11_*` | Delivery is at-least-once: a crash after sending can repeat an email |
| M12 | VERIFIED | Grades and attendance remember the classroom | `grade`, `attendance`, `report` | V50 | YearEndApiTest `m12_*` | Older rows were filled with the classroom at migration time |
| M13 | VERIFIED | Teachers limited to assigned classes; report cards to homeroom teacher | `common/security`, `report` | — | AccessScopeApiTest `m13_*` | `app.security.teacher-scope=SUBJECT` restores the wider rule |
| M14 | VERIFIED | Conversation access requires the link to still exist | `messaging/ConversationServiceImpl` | — | AccessScopeApiTest `m14_*` | The remaining side sees a closed conversation (409 on send) |
| M15 | VERIFIED | One rollover result per student per cycle | `rollover/*` | V50 | YearEndApiTest `m15_*` | Cycle is the calendar year, so December and January runs count as different cycles |
| M16 | VERIFIED | Unknown account answers 401 | `auth/JwtAuthenticationFilter` | — | AuthSecurityApiTest `m16_*` | The test checks the response, not the log output |
| M17 | VERIFIED | Same answer either way; email sent off the request thread; token consumed atomically | `auth/*` | — | AuthSecurityApiTest `m17_*` | Response timing was not measured |
| M18 | VERIFIED | Teachers read only their own students, enrollments and guardians | `student`, `enrollment`, `guardian` services | — | AccessScopeApiTest `m18_*` | A teacher with no timetable slot or homeroom sees no students |

### Low

| ID | Status | What changed or why not | Evidence | Remaining limitation |
| --- | --- | --- | --- | --- |
| L1 | VERIFIED | Teacher email and phone hidden from students and parents | AccessScopeApiTest `l1_*` | — |
| L2 | VERIFIED | `prod` profile with Swagger off; `local` is only the default profile | ProductionProfileTest | Swagger stays public outside `prod` |
| L3 | VERIFIED | SQL logging and open-in-view off; service methods are transactional | ApiReadSmokeTest (all reads, all roles) | — |
| L4 | FIXED | Foreign-key and filter indexes (V48, V50) | Migrations apply | Query plans not measured |
| L5 | VERIFIED | `CHECK` constraints (V48) | MigrationUpgradeTest | `enrollments.term_id` is still nullable because old rows may lack it |
| L6 | FIXED | Grouped queries replace the per-row ones | Unit tests | Not benchmarked |
| L7 | FIXED | Stable order with ID tie-breaker; whole lists sorted | Unit tests for paged lists | No dedicated test for whole lists |
| L8 | DEFERRED | Assessment weighting was added in Phase 2 (V53). Khmer still needs a bundled Unicode font and text shaping that OpenPDF does not provide | `grading/ResultCalculator`, `report/ReportServiceImpl`; tests `ResultCalculatorTest`, `GradingApiTest` | Report cards cannot print Khmer |
| L9 | FIXED | One `Clock`; `app.time-zone` sets the application zone and job schedules | — | Blank setting still means the server's zone |
| L10 | VERIFIED | Definition documented: only `PRESENT` counts; each status is returned separately | ReportServiceImplTest | The school may prefer to count `LATE` |
| L11 | DEFERRED | Applied migrations must not change, and deleting seeded rows could delete data now in use | — | A new database still receives sample rows |
| L12 | FIXED, PARTLY UNVERIFIED | Dockerfile, CI workflow, dependency review, updated project notes. Actuator and a container health check added in the final phase | Compose and CI files parse; `ActuatorApiTest` has not run | Image build, health endpoints and CI unverified; run `git rm --cached .DS_Store` |
| L13 | FIXED | OpenAPI description rewritten | — | — |
| L14 | FIXED | Grade updates notify; optional timetable fields documented in OpenAPI | GradeNotificationListenerTest | Fields stay optional for non-teaching slots |

### Found during implementation

| ID | Severity | Finding | Status | Fix and test |
| --- | --- | --- | --- | --- |
| N1 | High | Starting a parent–teacher conversation always failed: the row was inserted before the required `last_message_at` was set. Present before these changes | VERIFIED | `messaging/ConversationServiceImpl`; AccessScopeApiTest `m14_*` and ApiReadSmokeTest start conversations |

## 7. Final review (Phases 5 and 6), 30 November 2026

Findings from the final phases. The earlier sections are unchanged records. Final run: **533 tests, 0 failures, 0 errors, 0 skipped**, with `ActuatorApiTest` (3 tests) excluded; migrations clean and upgraded from V46 through V60. Coverage and the limits of this run are in [SUMMARY.md](../SUMMARY.md), section 20.

Status: **VERIFIED** = covered by a passing test or a recorded check. **UNVERIFIED** = implemented, never run. **PARTIAL**, **BLOCKED** and **DEFERRED** as written.

| ID | Severity | Finding | Status | Change and evidence | Remaining limitation |
| --- | --- | --- | --- | --- | --- |
| F1 | High | Renaming a subject or changing credits rewrote past transcripts and GPAs | VERIFIED | V60 snapshot on each enrollment; RecordIntegrityApiTest, MigrationUpgradeTest | Old rows hold the values current at migration, flagged `snapshot_backfilled` |
| F2 | High | An enrollment with grades or attendance could be moved to another student, subject or term | VERIFIED | `EnrollmentRecords` rules, 409; RecordIntegrityApiTest | A wrong snapshot needs a new enrollment |
| F3 | Medium | Changing scales, weights or a term's year altered locked results | VERIFIED | `LockedResults`, `ScaleKeepingTermMoves`; RecordIntegrityApiTest | Locked grades also block default-scale changes |
| F4 | Medium | Timetable, exams, lesson changes, holidays and teacher leave did not check each other | VERIFIED | Rule interfaces under one schedule lock; ScheduleIntegrityApiTest | Weekly timetable has no effective dates; an exam replaces the class's own lesson |
| F5 | Medium | Finance reports totalled and paged in memory | VERIFIED | `finance/FinanceQueries`; FinanceReportQueryApiTest | Collections export loads its whole range; some per-invoice lookups in jobs; not benchmarked |
| F6 | High | A locally built jar contained `application-local.properties` | PARTIAL | Jar plugin and ignore-file exclusions, `scripts/check-jar.sh`; positive and negative check on an offline plain jar | Executable jar and image not built. Jars built earlier still contain the file: delete them |
| F7 | Low | Database error detail could put stored values into logs | FIXED, no dedicated test | `logServerErrorDetail=false` | Other libraries' messages were not reviewed one by one |
| F8 | Low | Audit log had no retention setting and did not record exports | VERIFIED | `AuditRetention`, `AuditInterceptor`; AccountAuditSettingsApiTest | Sign-ins refused before a controller are still not recorded |
| F9 | Low | Files left by an interrupted upload or delete were never found | VERIFIED | `OrphanFileCleanup`; OrphanFileCleanupTest | Deleting is opt-in; assumes one database per upload directory |
| F10 | Low | No health or metrics endpoints | UNVERIFIED | Actuator, restricted exposure, liveness and readiness | Needs the dependency downloaded and `ActuatorApiTest` run |
| F11 | Low | Virus scanning of uploads | DEFERRED | Needs an external scanning service | Office files are checked only for the ZIP signature |

Reviewed without change: service-level role checks and record ownership; upload extension, signature, size, count, random storage names and authenticated download; request records holding passwords are not logged. This was a code review with the existing access tests, not a penetration test.

## 8. Phase 7: role and workflow refinement, 1 December 2026

The earlier sections are unchanged records.

**Developer verification of the Phase 6 code (schema V60), reported by the developer:** 536 tests with no failures, errors or skips; `mvn clean verify` successful; JaCoCo report for 435 classes; all 60 migrations validated; an existing database upgraded from V46 to V60; the application, PostgreSQL, Redis and Mailpit containers healthy; Actuator health, liveness and readiness `UP`; Swagger UI working; `scripts/check-jar.sh` passed; local JWT and admin seed settings fixed. This supersedes the "unverified" status of F10 and of the build, health and Compose parts of F6 and L12. The GitHub Actions run is still unconfirmed.

**Phase 7 verification (schema V63, build environment):** 550 tests, 0 failures, 0 errors, 0 skipped, `ActuatorApiTest` (3 tests) not run there. Details and coverage are in [SUMMARY.md](../SUMMARY.md), section 20. Not yet repeated on the developer's machine.

**Post-merge verification, 2 December 2026 (`main` at `5698e14`):** 550 tests and 92.9% line coverage re-measured; 85 live role and workflow checks passed on an isolated demo database. One defect found and fixed: a PDF receipt requested as JSON returned 500 and now returns 406 (test added). Not run: `./mvnw clean verify`, Docker, Actuator, CI, executable-jar check. Details are in [SUMMARY.md](../SUMMARY.md), section 20.

Status words are those of section 7.

| ID | Severity | Finding | Status | Change and evidence | Remaining limitation |
| --- | --- | --- | --- | --- | --- |
| W1 | Medium | The weekly timetable had no dates, so replacing a slot rewrote history, and a former teacher assignment could not be ended without deleting it | VERIFIED | V61, `PATCH /api/timetables/{id}/end`, date-aware clash checks; TimetableHistoryApiTest | An in-place edit or delete of a live slot still changes how past weeks read |
| W2 | Medium | Teacher access to classes, students and conversations followed any slot, whenever it applied | VERIFIED | Only slots in force today (or homeroom) count; TimetableHistoryApiTest | Grades and attendance are reached through the current slot; a former teacher loses access to old records |
| W3 | Low | An administrator could not reset a compromised or forgotten password | VERIFIED | Old password voided, sessions and tokens ended, owner emailed; the administrator never sees a password; AccountAndFamilyAccessApiTest | Needs working email; the token lasts 15 minutes |
| W4 | Medium | A parent still listed absence excuses for a child no longer linked to them | VERIFIED | List filtered by current links; AccountAndFamilyAccessApiTest | — |
| W5 | Low | Leave and excuses could be rejected without a reason the family or requester would see | VERIFIED | Note required (400) and included in the notification; AccountAndFamilyAccessApiTest | Behaviour change for API clients |
| W6 | Low | Parents could not download a linked child's report card; homeroom teachers could not see class performance | VERIFIED | Ownership checked before the lookup; AccountAndFamilyAccessApiTest | — |
| W7 | Medium | Rollover was tied to the calendar year, so a year ending in mid-year could be processed twice or under the wrong cycle | VERIFIED | `RolloverCycles` records the academic year; earlier calendar-year records still count; YearEndApiTest, RolloverServiceImplTest | Falls back to the calendar year when no recent year exists |
| W8 | Low | Assignment marks had to be typed into the gradebook again; no list of missing work | VERIFIED | Draft grades only, one per submission (V62), row lock; progress and missing lists; GradebookAndAppealApiTest | Conflicting grades are skipped and reported |
| W9 | Medium | Students had no recorded way to question a grade | VERIFIED | V63; own visible grades only, one pending per grade, no self-decision, never changes the grade; GradebookAndAppealApiTest | Teachers are not notified, only counted on the dashboard |
| W10 | Low | A teacher was not told when a grade was returned for correction | VERIFIED | `GRADE_RETURNED` notification; GradebookAndAppealApiTest | — |

Reviewed without change: failed sign-ins are audited without request bodies; leave cannot be approved by its requester; students cannot write grades or mark invoices paid; completed payments change only through reversals. This was a code review with access tests, not a penetration test.
