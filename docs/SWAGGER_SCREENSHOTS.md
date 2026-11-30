# Portfolio screenshot checklist

Prepare: local application, demo data (`scripts/demo_data.py`), a browser at
<http://localhost:8080/swagger-ui/index.html>. Use only fictional records.

Before saving any picture, check that **no access token, refresh token or password** is
visible. The Authorize dialog and the login response both show them: crop or blur.

| # | Picture | Sign in as | Where |
| --- | --- | --- | --- |
| 1 | Swagger overview: title, description, groups | — | page top, groups collapsed |
| 2 | Signing in (tokens blurred) | admin | `POST /api/auth/login` |
| 3 | Who may call an operation, and its error responses | — | expand `POST /api/students` |
| 4 | Academic management | admin | `GET /api/academic-years` |
| 5 | Enrollment | admin | `GET /api/enrollments` |
| 6 | Attendance | teacher | `GET /api/attendances` |
| 7 | Exams | admin | `GET /api/exam-sessions` |
| 8 | Grading | admin | `GET /api/grades` |
| 9 | Finance report | admin | `GET /api/finance/outstanding` |
| 10 | A generated PDF (receipt or transcript) | admin | `payments` receipt, or `/api/students/{id}/transcript/pdf` |
| 11 | Dashboard | admin | `GET /api/admin/dashboard` |
| 12 | Parent's view of a child | parent | `GET /api/students/{studentId}/submissions` |
| 13 | Access refused | student | `GET /api/audit-log` (403) |
| 14 | Validation error naming fields | admin | `POST /api/students` with `{}` |
| 15 | Health check with components | admin | `/actuator/health` in Postman |
| 16 | Architecture diagram | — | `docs/ARCHITECTURE.md` on GitHub |
| 17 | Database diagram | — | `schema.dbml` in dbdiagram.io |
| 18 | Test results | — | end of `./mvnw clean verify` |
| 19 | Coverage report | — | `target/site/jacoco/index.html` |
| 20 | Passing CI run | — | GitHub Actions, only after it has really passed |

Save as `docs/screenshots/NN-short-name.png` and link the best three or four from README.md.
