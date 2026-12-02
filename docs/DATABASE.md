# Database diagram

The main tables and relationships. Every table and column is in [`schema.dbml`](../schema.dbml)
(paste it into <https://dbdiagram.io>) and in SUMMARY.md, section 10.

## People and teaching

```mermaid
erDiagram
    users |o--o| students : "signs in as"
    users |o--o| teachers : "signs in as"
    users |o--o| guardians : "signs in as"
    guardians }o--o{ students : "cares for"
    teachers }o--o{ subjects : teaches
    class_rooms |o--o{ students : holds
    teachers |o--o{ class_rooms : "is homeroom of"
    students ||--o{ enrollments : takes
    subjects ||--o{ enrollments : in
    terms |o--o{ enrollments : during
    enrollments ||--o{ grades : receives
    enrollments ||--o{ attendances : records
    academic_years |o--o{ terms : contains
```

## Timetable and assignments

```mermaid
erDiagram
    class_rooms |o--o{ timetables : follows
    teachers |o--o{ timetables : leads
    subjects |o--o{ timetables : covers
    subjects ||--o{ assignments : sets
    teachers ||--o{ assignments : writes
    assignments ||--o{ submissions : collects
    students ||--o{ submissions : sends
    submissions ||--o{ submission_attempts : keeps
    submissions ||--o| assignment_grades : "was graded as"
    grades ||--o| assignment_grades : "came from"
    students ||--o{ grade_appeals : raises
```

A timetable slot may carry `valid_from` and `valid_to` dates; two slots clash only when
their dates overlap. A grade appeal stores the grade's ID without a foreign key, so it
survives if a returned draft grade is deleted.

## Exams

```mermaid
erDiagram
    terms ||--o{ exam_periods : schedules
    exam_periods ||--o{ exam_sessions : contains
    rooms ||--o{ exam_sessions : hosts
    class_rooms ||--o{ exam_sessions : sits
    subjects ||--o{ exam_sessions : examines
    teachers |o--o{ exam_sessions : invigilates
```

## Money

```mermaid
erDiagram
    terms ||--o{ fee_structures : prices
    fee_structures |o--o{ invoices : creates
    students ||--o{ invoices : owes
    invoices ||--o{ payments : receives
    invoices ||--o{ invoice_adjustments : changes
    invoices ||--o{ installments : "is split into"
    students ||--o{ student_scholarships : holds
    scholarships ||--o{ student_scholarships : awards
```
