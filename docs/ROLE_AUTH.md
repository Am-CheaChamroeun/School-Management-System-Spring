> Historical planning note from before authorization was built. For the current rules see
> [API_PERMISSIONS.md](API_PERMISSIONS.md) (per endpoint) and [SUMMARY.md](../SUMMARY.md), sections 7 and 8.

Good catch on my end — the current GlobalExceptionHandler has a catch-all @ExceptionHandler(Exception.class) that returns 500. Since @PreAuthorize throws AccessDeniedException inside the controller call (via AOP), @ControllerAdvice catches it before Spring Security's RestAccessDeniedHandler ever sees it — so without a fix, authorization failures would wrongly come back as 500s instead of 403s. That's now part of the plan below.

Plan: Role-Based Authorization (RBAC)

1. Enable method security
Add @EnableMethodSecurity to SecurityConfig so @PreAuthorize annotations work on service/controller methods.

2. Fix exception handling gap
Add @ExceptionHandler(AccessDeniedException.class) to GlobalExceptionHandler returning 403 with the same JSON shape RestAccessDeniedHandler uses — otherwise authorization failures thrown via @PreAuthorize get swallowed by the existing catch-all and return 500.

3. Role gates per feature (@PreAuthorize on service methods)
- Student, Teacher, Subject, ClassRoom, Timetable: create/update/delete → ADMIN only. Reads → any authenticated user (not sensitive/directory-style data).
- Enrollment: create/update/delete → ADMIN only. Reads → ADMIN/TEACHER unrestricted, STUDENT scoped to self (see #4).
- Attendance, Grade: create/update → ADMIN or TEACHER (teachers record these). delete → ADMIN only. Reads → scoped for STUDENT (see #4).
- Invoice, Payment: create/update/delete → ADMIN only (financial records). Reads → scoped for STUDENT (see #4) — this is the most privacy-sensitive data.
- UserAccountController: already covered by the existing /api/users/** → ADMIN rule in SecurityConfig; no change needed.

4. "Own data" row-level scoping for STUDENT role
Add a small CurrentUserProvider bean wrapping SecurityContextHolder (keeps services testable by mocking one bean, instead of sprinkling @AuthenticationPrincipal through every controller). In the scoped services (Enrollment, Attendance, Grade, Invoice, Payment):
- getById: after fetching, if caller is STUDENT and the record doesn't belong to them → throw AccessDeniedException.
- getAll: if caller is STUDENT, filter the query to their own records instead of findAll (new repo methods like findByStudent_User_Id(...)/findByEnrollment_Student_User_Id(...), paged).

Needs two new repo lookups: StudentRepository.findByUserId, TeacherRepository.findByUserId — to map a logged-in User to their Student/Teacher row (since UserPrincipal.getId() is the User id, not the Student/Teacher id).

5. Scope notes / deliberate simplifications
- Timetable stays read-open to all authenticated users (it's a published schedule, not private data) — only mutations are gated.
- Teacher-level "only your own classes" scoping is not included in this pass (Teacher↔Subject is many-to-many with no direct classroom link, making it a bigger follow-up) — flagged as a known gap, not solved now.

6. Tests
Extend existing *ServiceImplTest classes with cases per role (e.g. student fetching another student's invoice → AccessDeniedException), reusing current Mockito patterns already in the test suite.

Want me to go ahead and implement this, or adjust anything first (e.g. include teacher-level scoping now, or change which mutations teachers are allowed)?
