# School Management System — Feature Inventory

Reviewed on `main` at commit `26a647b`. The project is a Spring Boot REST backend with **141 API operations**, **29 controllers**, **27 database tables**, and **46 Flyway migrations**.

## 1. Authentication and accounts

- **Login, refresh, and logout** (`/api/auth`). Email and password login returns a JWT access token and a refresh token. Refresh rotates the token pair. Logout revokes the submitted refresh token.
- **Password recovery and change.** Users can reset a forgotten password using an expiring token sent by email. Signed-in users can change their password by supplying their current one. Passwords use BCrypt. Redis stores hashed refresh and reset tokens.
- **Role-based access.** The four roles are `ADMIN`, `TEACHER`, `STUDENT`, and `PARENT`. Administrators create login accounts for existing teacher, student, and guardian profiles through `/api/users`. Guardian accounts use the `PARENT` role. A configured administrator account is seeded at startup if it is missing.
- **Student record access.** Students can view their own profile, enrollments, attendance, grades, invoices, and payments. Parents can access those records for linked children. Administrators and teachers can list student and guardian profiles.

## 2. School records

| Feature | What it supports |
| --- | --- |
| **Students** (`/api/students`) | Create, list, view, update, and delete profiles with name, email, date of birth, phone, classroom, and status. The directory defaults to `ACTIVE` and can show `GRADUATED` students. Students can update their own phone number. |
| **Teachers** (`/api/teachers`) | Manage teacher profiles and assign multiple subjects to a teacher. Teachers can update their own phone number. Subject assignments are used in scheduling, grading, attendance, and assignment permissions. |
| **Guardians** (`/api/guardians`) | Manage guardian contact records and link guardians to multiple students. These links determine the parent's dashboard, student record access, absence excuses, and messaging eligibility. |
| **Classrooms** (`/api/classrooms`) | Manage classroom names, grade levels, capacities, and optional homeroom teachers. Classroom assignments connect students to timetables, grade-level fees, and classroom workflows. |
| **Subjects** (`/api/subjects`) | Manage subject names, codes, and credit values. Subject responses include assigned teachers. Students can list subjects they have yet to enroll in for the current term. |

## 3. Academic calendar, enrollment, and timetables

- **Academic terms** (`/api/terms`). Administrators manage names and date ranges, choose the current term, and open or close registration. Activating a term clears the previous term's current flag.
- **Enrollment** (`/api/enrollments`). Records link students, subjects, and terms with `ACTIVE`, `COMPLETED`, or `DROPPED` status. Administrators manage enrollment records. Active students can self-enroll while current-term registration is open. A student can enroll in each subject once per term and take it again in a later term. Historical enrollments remain editable after graduation.
- **Weekly timetables** (`/api/timetables`). Administrators manage recurring slots with weekday, start time, end time, room label, classroom, subject, and teacher. Schedules can be retrieved by teacher or classroom. The service validates time order and teacher qualifications and checks for overlapping slots for the same teacher or classroom.
- **Holidays** (`/api/holidays`). Administrators manage named holiday date ranges with optional descriptions.
- **Exam periods** (`/api/exam-periods`). Administrators manage named exam periods by term and exam type. Date ranges must fit within the term. Lists can be filtered by term.

## 4. Attendance, leave, and on-site presence

- **Subject attendance** (`/api/attendances`). Teachers and administrators record attendance against student enrollments, individually or in bulk. Statuses are `PRESENT`, `ABSENT`, `LATE`, and `EXCUSED`. Each bulk request covers one subject and date. Teacher writes are checked against assigned subjects.
- **Leave requests** (`/api/leave-requests`). Students and teachers can submit a date range and reason, view their request history, and cancel their own pending requests. Administrators review requests, and homeroom teachers can approve or reject requests for students in their classroom. Decisions can include a review note and trigger an in-app notification.
- **Absence excuses** (`/api/absence-excuses`). Parents can request an excuse for a linked child for dates up through today and track the decision. Administrators and the child's homeroom teacher can review pending requests. Approval changes existing `ABSENT` records in the selected range to `EXCUSED` and records how many entries changed. On submission, the homeroom teacher can receive an in-app notification. The parent receives the decision in-app.
- **Check-in and check-out** (`/api/check-ins`). Students and teachers can start and end on-site sessions from configured IP ranges. The server records arrival and departure times and source IPs. Users can have one open session at a time and view their own paginated history. Administrators can view all sessions. These sessions are stored separately from subject attendance.

## 5. Grades, assignments, and report cards

- **Grades** (`/api/grades`). Teachers and administrators enter and update scores for quizzes, assignments, midterms, and finals. Bulk entry covers one subject, exam type, and date. Numeric scores map to A, B, C, D, or F using cutoffs of 90, 80, 70, and 60. New grades can trigger a student email and in-app notifications for the student and linked guardians.
- **Assignments** (`/api/assignments`). Administrators and eligible teachers create and update assignments with subject, teacher, title, description, and due date. Student lists are based on active enrollments, and teacher lists are based on assigned subjects. Administrators can delete assignments.
- **Submissions** (`/api/assignments/{assignmentId}/submissions`). Students can submit text once per assignment. The API records the submission time and marks it `ON_TIME` or `LATE`. Administrators and teachers of the subject can list submissions.
- **PDF report cards** (`/api/students/me/report-card` and `/api/students/{id}/report-card`). Students download their own report card for a selected term. Teachers and administrators can request a report card by student ID. The PDF includes subjects, exam types and dates, scores, subject averages, and an overall average.

## 6. Announcements and parent–teacher messaging

- **Announcements** (`/api/announcements`). Administrators can publish to everyone, teachers, students, parents, or a specific classroom. Homeroom teachers can publish to their own classroom and edit or delete notices they authored. The personal feed uses role and classroom links to determine visibility. Pinned notices appear first, followed by newest-first ordering. New notices create in-app notifications for the selected audience.
- **Parent–teacher conversations** (`/api/conversations`). Each conversation is about a specific student. Parents can look up and contact their child's homeroom teacher or teachers scheduled for the child's classroom. Eligible teachers can start a conversation with a linked guardian. Participants can send replies, view paginated messages, see unread counts, and mark conversations as read. Administrators have read access. New messages can notify the other participant in-app.

## 7. Year-end rollover

- **Preview** (`POST /api/rollover/preview`). An administrator maps current classrooms to next-year classrooms, identifies graduating classrooms, and selects students who will stay. The preview shows promotion, graduation, and held-back counts, capacity issues, and warnings about populated classrooms omitted from the plan.
- **Execute** (`POST /api/rollover/execute`). The service recalculates the plan, checks capacity, and applies it in one database transaction. Promoted students move to the destination classroom. Graduates receive `GRADUATED` status and are detached from their classroom while retaining their records. Students and linked guardians can receive promotion or graduation notifications after the transaction commits.

## 8. Fees, invoices, and payments

- **Fee structures** (`/api/fee-structures`). Administrators maintain fee descriptions and amounts by grade level and term. A daily job creates missing invoices for students in matching grade levels for the current term. Generated invoices are due at the end of the term.
- **Invoices** (`/api/invoices`). Administrators can also create and edit individual invoices. A daily job marks unpaid or partially paid invoices overdue after their due date and notifies students and linked guardians in-app. Invoices with recorded payments are protected from deletion.
- **Payments** (`/api/invoices/{invoiceId}/payments`). Administrators record payments received by cash, bank transfer, or card. Partial payments are supported, overpayments are rejected, and recorded payments update the invoice status. Students and parents can view payment history for their own or linked-child invoices.

## 9. Dashboards, reports, and notifications

| API | What it returns |
| --- | --- |
| **Admin dashboard** (`/api/admin/dashboard`) | Active student count, teacher and classroom totals, active enrollments this term, overdue invoice count and total face value, and the current week's attendance rate. |
| **Student dashboard** (`/api/students/me`) | Profile, weekly classroom timetable, five recent grades, attendance rate, and outstanding invoices. |
| **Teacher dashboard** (`/api/teachers/me`) | Profile, today's schedule, classrooms taught, distinct students actively enrolled in the teacher's subjects this term, and the count of those enrollments with no grade recorded. |
| **Parent dashboard** (`/api/parents/me`) | A student dashboard summary for each linked child. |
| **Administrative reports** (`/api/reports`) | Grade counts and average scores per subject for a selected classroom, plus attendance rates by classroom over a selected date range. |
| **Notification inbox** (`/api/notifications`) | Personal notifications with read status. Users can mark their own notifications as read. Events include grades, overdue invoices, leave decisions, announcements, absence excuses, promotions, graduations, and new messages. |

## 10. Repository and verification

- PostgreSQL stores school records, and Flyway manages the schema and sample data. Redis stores authentication tokens. SMTP handles email, and Mailpit captures local test mail. OpenPDF generates report cards.
- Shared API behavior includes request validation, structured JSON errors, and pagination on many lists. Swagger UI is available at `/swagger-ui/index.html`, and OpenAPI JSON is exposed at `/v3/api-docs`.
- The Postman collection covers all 141 API operations. The source tree reviewed here matches a tested merge snapshot with **327 passing unit tests**. Database integration tests were excluded from that run because Docker was unavailable.

[Database schema](schema.dbml) · [Postman collection](postman/school-management-system.postman_collection.json) · [Docker Compose](docker-compose.yml) · [Check-in details](docs/CHECKIN_CHECKOUT.md) · [Fees and payments](docs/FEE_AND_PAYMENT.md)
