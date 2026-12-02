# School Management System API: Portfolio Content

**Backend only. There is no web or mobile client.** Do not describe it as production-ready.

**GitHub:** https://github.com/Am-CheaChamroeun/School-Management-System-Spring (branch `main`). No live demo URL exists.

## Title
School Management System API

## Card text
Role-based Spring Boot REST API for school administration: admissions, timetables, attendance, grading and fees, with four roles and strict ownership rules.

## Description
A single-school backend built with Java 17 and Spring Boot 4. Administrators, teachers, students and parents each see only what they are allowed to see. The API covers the school year: admissions and enrollment, dated timetables, attendance with excuses and corrections, assignments feeding a gradebook, a grade lifecycle with appeals, and finance with scholarships, installments and payment reversals. It was built as a learning project and verified with an integration test suite against a real PostgreSQL database.

## Objectives
- Learn and demonstrate layered Spring Boot design (controller, service, repository, DTO) at realistic size.
- Model real school rules: state machines, audit history, ownership checks.
- Keep changes safe: versioned migrations and tests for every workflow.

## Features by role
- **Admin:** accounts, password reset, session revocation, admissions, classrooms, terms and years, grade approval and publishing, appeals, finance, rollover, reports.
- **Teacher:** own timetable and roster, attendance, assignments and review, gradebook, grade submission, messaging with parents.
- **Student:** own dashboard, submissions, published grades, report card, transcript, invoices, receipts, appeals.
- **Parent:** linked children only: attendance, grades, excuses, invoices, receipts, messaging.

## Tech stack
Java 17, Spring Boot 4.1, Spring Security (stateless JWT), Spring Data JPA, Flyway, PostgreSQL, Redis, Bean Validation, springdoc OpenAPI, OpenPDF, Maven, Docker Compose, JUnit, Mockito, Testcontainers, JaCoCo, GitHub Actions.

## Architecture
Package-by-feature, thin controllers, business rules in services, DTOs at the edge, central error handling. Scheduled jobs for invoices, overdue status, reminders and cleanup. See `diagrams/sms-architecture.webp`.

## Database
59 tables, 63 Flyway migrations (never edited after applying). See `sms-erd-overview.webp` and `sms-erd-full.webp`.

## Security
Short-lived access tokens (15 min), refresh tokens stored hashed in Redis and revocable, password reset tokens, role checks on service methods plus record-level ownership checks, audit trail, uniform responses for password recovery. See `sms-authentication.webp`.

## Key workflows
Admission and enrollment, attendance and corrections, grading and appeals, finance and reversals (see `diagrams/`).

## Testing
550 tests passing in the last measured run, line coverage 92.9% (JaCoCo). 553 expected on a full `./mvnw clean verify` (adds 3 Actuator tests). 85 live role and workflow checks on a demo database all behaved as designed. Details: VERIFICATION_REPORT.md.

## Challenges
- Correct history: dated timetable slots so past attendance still points at the right lesson.
- Money: payment idempotency keys, reversals that keep the original record, balances that always match.
- Ownership: teachers, students and parents limited to their own records everywhere.
- A defect found in verification: a PDF receipt requested as JSON returned 500; now 406, with a test.

## Statistics (measured)
283 API operations · 59 controllers · 59 tables · 63 migrations · 4 roles · 550 tests · 92.9% line coverage.

## Assets
Cover, 8 diagrams, 16 API and engineering images, 74 s video. 4 images are still manual (MANUAL_TASKS.md).
