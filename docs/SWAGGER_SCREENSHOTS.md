# Swagger screenshot checklist

Prepare: local application, demo data (`scripts/demo_data.py`), a browser at
<http://localhost:8080/swagger-ui/index.html>. Use only the fictional demo records.

Before saving any picture, check that **no access token, refresh token or password** is
visible. The Authorize dialog and the login response both show them: crop or blur.

| # | Picture | Sign in as | Call |
| --- | --- | --- | --- |
| 1 | Overview: title, description and groups | — | (page top, groups collapsed) |
| 2 | Signing in (tokens blurred) | admin | `POST /api/auth/login` |
| 3 | Role dashboard | admin | `GET /api/dashboard` |
| 4 | Paged list with metadata | admin | `GET /api/students` |
| 5 | Teacher's day | teacher | `GET /api/teachers/me` |
| 6 | Calendar | student | `GET /api/calendar` |
| 7 | Access refused | student | `GET /api/audit-log` (403) |
| 8 | Validation error naming fields | admin | `POST /api/students` with an empty body `{}` |
| 9 | CSV check with row errors | admin | `POST /api/imports/students` with a faulty file |
| 10 | Finance report | admin | `GET /api/finance/outstanding` |
| 11 | Parent's view of a child | parent | `GET /api/students/{studentId}/submissions` |
| 12 | A generated PDF | admin | a payment receipt under `payments` |

Save as `docs/screenshots/NN-short-name.png` and link the best three or four from README.md.
