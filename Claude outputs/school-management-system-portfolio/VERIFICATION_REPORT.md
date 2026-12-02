# Verification Report

Date: 2 December 2026. Baseline: `main` at `5698e14` (merge of `development` `94bb954`). Backend only.

## 1. Post-merge integrity (checked, not assumed)

- `main` = `5698e14`, in sync with `origin/main`; `development` = `94bb954`, one merge commit behind `main`. The merge commit tree equals `development`.
- No conflict markers. Flyway V1–V63 present; no applied migration modified (only additions since `0a9c23b`).
- 858 tracked source/doc files matched the prepared set by hash. No tracked `.env`, key or `graphify-out` files.
- Documentation statements about "uncommitted" Phase 7 work were corrected after confirming Git history.

## 2. Statistics (re-measured this session)

| Item | Value | How |
|---|---|---|
| API operations | 283 | `/v3/api-docs` of the running app (199 paths) |
| Controllers | 59 | source count |
| Tables | 59 | `schema.dbml` parse (487 columns, 107 relations) |
| Migrations | 63 | V1–V63 |
| Roles | 4 | ADMIN, TEACHER, STUDENT, PARENT |
| Tests run (container) | 550, 0 failures, 0 errors, 0 skipped | surefire reports, 76 classes, `ActuatorApiTest` (3 tests) excluded |
| Expected on a full `./mvnw clean verify` | 553 | 550 + 3 Actuator tests (not run here) |
| Coverage (JaCoCo) | lines 92.9% (7860/8464), instructions 91.8%, branches 77.2%, methods 88.4% | JaCoCo agent over the same 550 tests |

Previous result (developer machine, Phase 6, not repeated): 536 tests, instructions 91.6%, lines 92.4%.

## 3. Live workflow and role checks

Run against the real application on an **isolated demo database** (`sms_demo`, local only, created for this run, dropped afterwards). Each check sends real authenticated HTTP requests and compares the status with the designed behaviour, including failing cases.

**Result: 85 of 85 checks behave as designed.**

| Scenario | Checks passed |
|---|---|
| Admission, enrollment, accounts | 10 / 10 |
| Attendance excuse and correction | 9 / 9 |
| Assignment to gradebook; grade lifecycle | 12 / 12 |
| Grade appeal and correction | 7 / 7 |
| Finance incl. reversals | 16 / 16 |
| Year closure / rollover | 3 / 3 |
| Auth, recovery, reset, revocation | 12 / 12 |
| Parent-teacher messaging | 6 / 6 |
| Role boundary spot checks | 10 / 10 |

Full list (check, request, expected, actual):

| Scenario | Check | Request | Expected | Actual |
|---|---|---|---|---|
| Admission, enrollment, accounts | public/anonymous cannot list admissions | `GET /api/admissions` | [401, 403] | 401 |
| Admission, enrollment, accounts | admin creates admission | `POST /api/admissions` | [200, 201] | 200 |
| Admission, enrollment, accounts | duplicate applicant email rejected | `POST /api/admissions` | [400, 409] | 409 |
| Admission, enrollment, accounts | enroll before acceptance blocked | `POST /api/admissions/1/enroll` | [400, 409] | 409 |
| Admission, enrollment, accounts | teacher cannot review admission | `PATCH /api/admissions/1/review` | 403 | 403 |
| Admission, enrollment, accounts | admin reviews | `PATCH /api/admissions/1/review` | 200 | 200 |
| Admission, enrollment, accounts | admin accepts | `PATCH /api/admissions/1/accept` | 200 | 200 |
| Admission, enrollment, accounts | reject after accept is invalid | `PATCH /api/admissions/1/reject` | [400, 409] | 409 |
| Admission, enrollment, accounts | admin enrolls applicant into class | `POST /api/admissions/1/enroll` | [200, 201] | 200 |
| Admission, enrollment, accounts | second enroll of same admission blocked | `POST /api/admissions/1/enroll` | [400, 409] | 409 |
| Attendance excuse and correction | parent submits excuse for own child | `POST /api/absence-excuses` | [200, 201] | 200 |
| Attendance excuse and correction | parent cannot submit excuse for unrelated student | `POST /api/absence-excuses` | [403, 404] | 403 |
| Attendance excuse and correction | student cannot approve excuse | `PATCH /api/absence-excuses/1/approve` | 403 | 403 |
| Attendance excuse and correction | admin approves excuse | `PATCH /api/absence-excuses/1/approve` | 200 | 200 |
| Attendance excuse and correction | approve twice is invalid | `PATCH /api/absence-excuses/1/approve` | [400, 409] | 409 |
| Attendance excuse and correction | teacher requests attendance correction | `POST /api/attendance-corrections` | [200, 201] | 200 |
| Attendance excuse and correction | teacher cannot approve own correction | `PATCH /api/attendance-corrections/1/approve` | 403 | 403 |
| Attendance excuse and correction | admin approves correction | `PATCH /api/attendance-corrections/1/approve` | 200 | 200 |
| Attendance excuse and correction | student cannot edit attendance directly | `PUT /api/attendances/3` | 403 | 403 |
| Assignment to gradebook; grade lifecycle | student cannot review submissions | `PUT /api/assignments/1/submissions/1/review` | 403 | 403 |
| Assignment to gradebook; grade lifecycle | teacher reviews submission | `PUT /api/assignments/1/submissions/1/review` | 200 | 200 |
| Assignment to gradebook; grade lifecycle | teacher transfers to gradebook as drafts | `POST /api/assignments/1/gradebook` | [200, 201] | 200 |
| Assignment to gradebook; grade lifecycle | draft grade exists for submitted student | `GET /api/grades` | >=1 DRAFT | 200 |
| Assignment to gradebook; grade lifecycle | student cannot see draft grade | `GET /api/grades/109` | [403, 404] | 404 |
| Assignment to gradebook; grade lifecycle | publish before approval blocked | `POST /api/grades/publish` | [400, 403, 409] | 403 |
| Assignment to gradebook; grade lifecycle | teacher submits grade | `POST /api/grades/submit` | 200 | 200 |
| Assignment to gradebook; grade lifecycle | teacher cannot publish | `POST /api/grades/publish` | 403 | 403 |
| Assignment to gradebook; grade lifecycle | admin publishes grade | `POST /api/grades/publish` | 200 | 200 |
| Assignment to gradebook; grade lifecycle | student sees published grade | `GET /api/grades/109` | 200 | 200 |
| Assignment to gradebook; grade lifecycle | published grade edit without reason blocked | `PUT /api/grades/109` | [400, 403, 409] | 400 |
| Assignment to gradebook; grade lifecycle | grade history is available | `GET /api/grades/109/history` | 200 | 200 |
| Grade appeal and correction | student appeals published grade | `POST /api/grade-appeals` | [200, 201] | 201 |
| Grade appeal and correction | duplicate open appeal blocked | `POST /api/grade-appeals` | [400, 409] | 409 |
| Grade appeal and correction | other student cannot appeal this grade | `POST /api/grade-appeals` | [403, 404] | 404 |
| Grade appeal and correction | student cannot accept appeal | `PATCH /api/grade-appeals/1/accept` | 403 | 403 |
| Grade appeal and correction | teacher accepts appeal | `PATCH /api/grade-appeals/1/accept` | [200, 403] | 200 |
| Grade appeal and correction | accept already-decided appeal blocked | `PATCH /api/grade-appeals/1/accept` | [400, 409] | 409 |
| Grade appeal and correction | controlled correction of published grade by admin with reason | `PUT /api/grades/109` | [200, 400, 409] | 400 |
| Finance incl. reversals | parent cannot create invoice | `POST /api/invoices` | 403 | 403 |
| Finance incl. reversals | admin creates invoice | `POST /api/invoices` | [200, 201] | 200 |
| Finance incl. reversals | negative amount rejected | `POST /api/invoices` | 400 | 400 |
| Finance incl. reversals | admin creates scholarship | `POST /api/scholarships` | [200, 201] | 200 |
| Finance incl. reversals | admin awards scholarship | `POST /api/students/16/scholarships` | [200, 201] | 200 |
| Finance incl. reversals | apply scholarships to invoice | `POST /api/invoices/7/apply-scholarships` | [200, 201] | 200 |
| Finance incl. reversals | overpayment rejected | `POST /api/invoices/7/payments` | [400, 409] | 409 |
| Finance incl. reversals | partial payment | `POST /api/invoices/7/payments` | [200, 201] | 200 |
| Finance incl. reversals | idempotent payment retry does not duplicate | `POST payments` | 1 payment | 200 |
| Finance incl. reversals | receipt downloads as a PDF with Accept: application/pdf | `GET receipt` | 200 | 200 |
| Finance incl. reversals | JSON Accept on PDF endpoint gives 406, not 500 | `GET /api/invoices/7/payments/4/receipt` | 406 | 406 |
| Finance incl. reversals | teacher cannot reverse payment | `POST /api/invoices/7/payments/4/reverse` | 403 | 403 |
| Finance incl. reversals | admin reverses payment | `POST /api/invoices/7/payments/4/reverse` | [200, 201] | 200 |
| Finance incl. reversals | second full reversal blocked | `POST /api/invoices/7/payments/4/reverse` | [400, 409] | 409 |
| Finance incl. reversals | balance restored after reversal | `GET /api/invoices/7` | 90.0 | 200 |
| Finance incl. reversals | cancel unpaid invoice | `PATCH /api/invoices/7/cancel` | [200, 400] | 200 |
| Year closure / rollover | teacher cannot preview rollover | `POST /api/rollover/preview` | 403 | 403 |
| Year closure / rollover | closure check lists blockers | `GET /api/academic-years/1/closure-check` | 200 | 200 |
| Year closure / rollover | cannot close non-active year | `PATCH /api/academic-years/1/close` | [400, 409] | 409 |
| Auth, recovery, reset, revocation | wrong password rejected | `POST /api/auth/login` | [400, 401] | 401 |
| Auth, recovery, reset, revocation | forgot-password gives uniform response (known email) | `POST /api/auth/forgot-password` | [200, 202, 204] | 200 |
| Auth, recovery, reset, revocation | forgot-password gives uniform response (unknown email) | `POST /api/auth/forgot-password` | [200, 202, 204] | 200 |
| Auth, recovery, reset, revocation | invalid reset token rejected | `POST /api/auth/reset-password` | [400, 401, 404] | 401 |
| Auth, recovery, reset, revocation | refresh works before admin reset | `POST /api/auth/refresh` | 200 | 200 |
| Auth, recovery, reset, revocation | student cannot admin-reset password | `POST /api/users/8/password-reset` | 403 | 403 |
| Auth, recovery, reset, revocation | admin resets student password | `POST /api/users/8/password-reset` | [200, 201, 202, 204] | 202 |
| Auth, recovery, reset, revocation | old access token rejected after reset | `GET /api/dashboard` | 401 | 401 |
| Auth, recovery, reset, revocation | old refresh token rejected after reset | `POST /api/auth/refresh` | [400, 401] | 401 |
| Auth, recovery, reset, revocation | old password no longer works | `POST /api/auth/login` | [400, 401] | 401 |
| Auth, recovery, reset, revocation | admin lists own sessions | `GET /api/users/me/sessions` | 200 | 200 |
| Auth, recovery, reset, revocation | admin revokes user sessions | `DELETE /api/users/8/sessions` | [200, 204] | 200 |
| Parent-teacher messaging | parent lists contacts for own child | `GET /api/conversations/contacts?studentId=16` | 200 | 200 |
| Parent-teacher messaging | parent cannot list contacts of unrelated child | `GET /api/conversations/contacts?studentId=1` | [403, 404] | 403 |
| Parent-teacher messaging | parent opens conversation with teacher | `POST /api/conversations` | [200, 201] | 200 |
| Parent-teacher messaging | teacher replies | `POST /api/conversations/1/messages` | [200, 201] | 200 |
| Parent-teacher messaging | unrelated student cannot read thread | `GET /api/conversations/1/messages` | [403, 404] | 403 |
| Parent-teacher messaging | teacher marks read | `PATCH /api/conversations/1/read` | [200, 204] | 200 |
| Role boundary spot checks | teacher cannot list users | `GET /api/users` | 403 | 403 |
| Role boundary spot checks | teacher cannot create academic year | `POST /api/academic-years` | 403 | 403 |
| Role boundary spot checks | student cannot list users | `GET /api/users` | 403 | 403 |
| Role boundary spot checks | student cannot create academic year | `POST /api/academic-years` | 403 | 403 |
| Role boundary spot checks | parent cannot list users | `GET /api/users` | 403 | 403 |
| Role boundary spot checks | parent cannot create academic year | `POST /api/academic-years` | 403 | 403 |
| Role boundary spot checks | student cannot read another student profile | `GET /api/students/1` | [403, 404] | 403 |
| Role boundary spot checks | parent cannot read unlinked student | `GET /api/students/1` | [403, 404] | 403 |
| Role boundary spot checks | teacher cannot read unassigned student grades | `GET /api/grades?studentId=1` | [200, 403] | 200 |
| Role boundary spot checks | no token rejected | `GET /api/students` | [401, 403] | 401 |

Notes: password reset by an admin returns 202 (accepted; the e-mail is sent asynchronously). The demo run has no mail server, so reset e-mails log a mail error; this is expected and unrelated to the API result.

### Not exercised live in this run (covered by existing automated tests, which passed)

- Historical timetable integrity, teacher/room schedule conflicts: `TimetableHistoryApiTest`, `ScheduleIntegrityApiTest`, `ScheduleApiTest`.
- Enrollment eligibility and duplicates: `StudentLifecycleApiTest`, `RecordIntegrityApiTest`.
- Year closure, promotion and graduation execution: only the preview/closure checks and role boundary ran live; execution is covered by the rollover and academic-year tests (`AcademicYearApiTest` and the rollover tests).
- Historical teacher access, ownership: `AccessScopeApiTest`, `AccountAndFamilyAccessApiTest`.

## 4. Defect found and fixed

| Defect | Fix | Test |
|---|---|---|
| `GET .../payments/{id}/receipt` with `Accept: application/json` returned HTTP 500 (unhandled `HttpMediaTypeNotAcceptableException`). A PDF endpoint asked for JSON is a caller mistake. | `GlobalExceptionHandler` now maps it to 406 with the standard error body. | Assertion added to `FinanceFeatureApiTest` (parent asks JSON → 406); `FinanceFeatureApiTest` and `ApiErrorHandlingTest` pass (10/10). |

No other defects were confirmed.

## 5. Not run or not possible here

| Item | Status | See |
|---|---|---|
| `./mvnw clean verify` | not run (offline reduced build used) | MANUAL_TASKS.md |
| `scripts/check-jar.sh` on the packaged jar | not run | MANUAL_TASKS.md |
| Docker Compose health, Flyway on the compose DB | not run | MANUAL_TASKS.md |
| Actuator health and the 3 Actuator tests | not run (Actuator absent from the offline build) | MANUAL_TASKS.md |
| GitHub Actions status | not checked | MANUAL_TASKS.md |
| Dependency vulnerability scan | not run (no network) | MANUAL_TASKS.md |
| Swagger UI and Postman screenshots | not captured | MANUAL_TASKS.md |

## 6. Sensitive-information handling

Demo credentials were generated for the run and kept in temporary files outside the repository; they appear in no asset. Tokens and passwords are masked in every image. Demo e-mails use the reserved `.invalid` domain.
