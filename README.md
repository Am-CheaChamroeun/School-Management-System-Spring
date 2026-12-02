# School Management System (backend)

A REST API for running a single school, built with Spring Boot, PostgreSQL and Redis.
It is a learning and portfolio project; there is no frontend. Swagger UI is the demo interface.

## What it does

| Area | Highlights |
| --- | --- |
| Accounts and security | JWT with refresh-token rotation, password reset (self-service and administrator-started), sessions, suspension, rate limits, audit log; roles ADMIN, TEACHER, STUDENT, PARENT with record-level checks |
| Academic life | Admissions, student lifecycle, academic years and terms, enrollment, rollover per academic year |
| Scheduling | Dated timetables that keep history, lesson changes and class rosters, holidays, exam periods and sessions, calendar |
| Teaching | Attendance with corrections and alerts, grading with review workflow and student grade appeals, transcripts, assignments with attachments, feedback, missing-work lists and a gradebook link |
| Finance | Fee invoices, payments and reversals, scholarships, installments, receipts, statements, reports (no payment gateway) |
| Communication | Announcements, messaging, notifications with preferences, retried email |
| Administration | Dashboards, school settings, CSV import and export |

Full detail, every endpoint and known limitations are in [SUMMARY.md](SUMMARY.md).

## Run it

You need Java 17 or newer and Docker.

```bash
# 1. Settings. -n never overwrites a file you already have.
cp -n .env.example .env
cp -n src/main/resources/application-local.properties.example \
      src/main/resources/application-local.properties
# 2. Edit both files: choose your own passwords and a long random jwt.secret
#    (openssl rand -base64 48). The database port must match DB_PORT.
# 3. Start PostgreSQL, Redis and Mailpit, then the application.
docker compose up -d
./mvnw spring-boot:run
```

- Swagger UI: <http://localhost:8080/swagger-ui/index.html>
- Health: <http://localhost:8080/actuator/health> (component details need an administrator token)
- Mailpit (catches all local email): <http://localhost:8025>

To run the application in Docker as well, fill the Docker settings in `.env` and use
`docker compose --profile app up --build`.

> Upgrading an existing database: back it up (and the uploads directory) first. See
> [SUMMARY.md](SUMMARY.md), "Manual setup requirements".

## Try it with demo data

With the application running locally:

```bash
read -r  -p "Admin email: "    ADMIN_EMAIL
read -rs -p "Admin password: " ADMIN_PASSWORD; echo
read -rs -p "Password for the demo accounts: " DEMO_PASSWORD; echo
export ADMIN_EMAIL ADMIN_PASSWORD DEMO_PASSWORD
python3 scripts/demo_data.py
```

It creates a small, entirely fictional school through the API. Use it on a development
database only. Then in Swagger call `POST /api/auth/login`, press **Authorize** and paste
the access token.

## Test it

```bash
./mvnw clean verify              # tests; coverage report in target/site/jacoco/index.html
bash scripts/check-jar.sh        # the jar must hold no local settings or keys
```

Integration tests start throwaway PostgreSQL and Redis containers (Testcontainers), so
Docker must be running. They never touch your development database.

## How it is built

One application, organised by feature: each package (`student`, `invoice`, `attendance`, ...)
holds its controller, service, repository, entities and DTOs. Controllers stay thin, rules
live in services, entities never leave the service layer, and Flyway owns the database schema.

- [Architecture diagrams](docs/ARCHITECTURE.md)
- [Database diagram](docs/DATABASE.md) and the full [schema.dbml](schema.dbml)
- [Postman collection](postman/school-management-system.postman_collection.json)
- [Audit and fixes](docs/AUDIT.md)
- [Who may call each endpoint](docs/API_PERMISSIONS.md)
- [Screenshot checklist](docs/SWAGGER_SCREENSHOTS.md)

## Honest status

Verification is recorded in [SUMMARY.md](SUMMARY.md), section 20.

- **Checked by the developer before the role and workflow refinement (schema V60):**
  `./mvnw clean verify` with 536 passing tests and a JaCoCo report, the upgrade of an existing
  database, healthy containers, the Actuator endpoints, Swagger UI and `scripts/check-jar.sh`.
- **The refinement itself (schema V63)** was tested in a separate environment: 550 tests pass,
  with the 3 Actuator tests not run there. Run `./mvnw clean verify` and
  `bash scripts/check-jar.sh` again before relying on it.
- **Not yet confirmed:** the GitHub Actions run and a full signed-in walkthrough for every role.

Not included: Excel files, Khmer text in PDF documents, QR attendance, bulk account
creation, malware scanning of uploads. A new database also receives a few sample teachers,
students and classes from early migrations.
