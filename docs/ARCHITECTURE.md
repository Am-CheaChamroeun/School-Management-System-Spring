# Architecture

Think of a restaurant: the **controller** is the waiter taking the order, the **service** is
the chef who knows the rules, the **repository** is the pantry keeper, an **entity** is an
ingredient as stored, and a **DTO** is the plate that reaches the table.

## System

```mermaid
flowchart LR
    client[Swagger UI / Postman / any HTTP client] -->|HTTPS + JWT| app[Spring Boot application]
    app -->|JPA, Flyway| db[(PostgreSQL)]
    app -->|refresh tokens, sessions, rate limits| redis[(Redis)]
    app -->|SMTP| mail[Mail server / Mailpit]
    app --> files[(Upload directory)]
    probe[Docker / load balancer] -->|/actuator/health| app
```

## One request

```mermaid
sequenceDiagram
    participant C as Client
    participant F as Filters
    participant W as Controller
    participant S as Service
    participant R as Repository
    participant D as PostgreSQL
    C->>F: request with access token
    F->>F: request ID, token and session check
    F->>W: signed-in user
    W->>W: validate the request DTO
    W->>S: call
    S->>S: role check, record-level check, business rules
    S->>R: read and write in one transaction
    R->>D: SQL
    S-->>W: response DTO
    W-->>C: JSON (errors go through one exception handler)
```

## Background work

```mermaid
flowchart TB
    event[Business change] -->|same transaction| outbox[(email_outbox)]
    poller[Email job] -->|claims rows, retries| outbox
    poller --> smtp[Mail server]
    nightly[Nightly jobs: overdue, fee invoices, reminders] -->|database job lock| db[(PostgreSQL)]
```

## Rules across features

A timetable change can clash with an exam, a holiday, leave or a moved lesson. So that the
timetable package does not depend on all of those, it declares a small rule interface
(`TimetableChangeRule`) and each other feature provides its own check. `HolidayRule`,
`TeacherDutyRule`, `ExamClashRule` and `TermMoveRule` work the same way. The checks run one
at a time, behind a database lock.

## Approval before records change

Two features suggest a change and leave the official record to the normal workflow. Sending
assignment marks to the gradebook only creates or updates **draft** grades, which still need
to be submitted and published. A student's grade appeal records a decision; a teacher or
administrator then returns and corrects the grade.

## Module groups

```mermaid
flowchart TB
    foundation[common, auth, user, audit, settings]
    people[student, teacher, guardian, admission, lifecycle, bulk]
    academic[academicyear, term, subject, classroom, enrollment, rollover]
    time[timetable, schedule, room, holiday, examperiod, examsession, calendar]
    teaching[attendance, grading, grade, gradeappeal, transcript, assignment]
    money[feestructure, invoice, scholarship, installment, finance]
    talk[notification, announcement, messaging, leave, absence]
    people --> foundation
    academic --> people
    time --> academic
    teaching --> time
    money --> academic
    teaching --> talk
    money --> talk
```

Arrows show the main direction of use; some modules also call each other directly.

## Decisions

| Choice | Why |
| --- | --- |
| One modular application | A single school does not need separate services |
| PostgreSQL constraints as well as service checks | Rules still hold when two requests arrive together |
| Redis for tokens and limits | Short-lived data that expires by itself |
| Email outbox table | A mail failure never undoes or loses a business change |
| Finance reports in SQL | The database adds up and pages; the application does not load every invoice |
| Subject copied onto each enrollment | Old transcripts stay as they were issued |
| Files outside the database | Keeps backups of records small; both must be backed up |
