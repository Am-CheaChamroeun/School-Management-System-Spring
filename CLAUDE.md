# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

A working Spring Boot backend for a single school (accounts, students, teachers, guardians, terms, enrollment, timetables, attendance, grades, assignments, communication, fees). `SUMMARY.md` is the source of truth for what exists and `docs/AUDIT.md` tracks known findings; read both before changing behaviour. Follow the patterns already in the code.

## Session workflow (Cowork and any other AI assistant)

Follow this to avoid re-reading the whole repository.

1. Read `SUMMARY.md` for implementation status. It is long: list its headings (`grep -n "^## " SUMMARY.md`) and read only the sections the task needs.
2. Read `docs/AUDIT.md`, section 6, for unresolved findings.
3. Before any broad search, query the code graph:
   ```bash
   bash scripts/graph.sh query "overdue invoices" --budget 800
   bash scripts/graph.sh affected "InvoiceRepository" --depth 1   # who depends on it
   bash scripts/graph.sh explain "PaymentServiceImpl.java"        # one file's connections
   bash scripts/graph.sh path "<node id>" "<node id>" --undirected
   ```
4. Use the results to pick the source files that matter.
5. Open and read those files before changing anything. **The source code is the truth.** The graph can be stale, and edges marked `INFERRED` are guesses. If a query finds nothing, search the source normally.
6. Make the change and verify it with tests.
7. Update `SUMMARY.md` and `docs/AUDIT.md`.
8. After meaningful source changes run `bash scripts/graph.sh refresh` (add `--force` after deleting or moving code).

Rules for the graph:

- Never load `graphify-out/graph.json`, `graph.html` or the Obsidian notes into context in bulk. Use the commands above with a small `--budget`.
- If `graphify-out/graph.json` is missing, run `bash scripts/graph.sh build` (about half a minute).
- Keep it code-only and local. Do not run `graphify extract` without `--code-only`, `graphify label`, `graphify add`, or any `graphify ... install` / `hook install` command.
- In Cowork, run the script where the project folder is available as a shell (the device shell). A new session installs Graphify by itself, which needs network access to PyPI and may need it to download Python. If that fails, say so and work from the source.
- If Cowork reports `Operation not permitted` while refreshing, old generated files could not be deleted. Ask for delete permission only if stale files are a problem.
- A class name that also has a constructor is ambiguous to `explain` and `path`: use the file name, or the full node id the command prints.

## This is a learning project

The user is building this to *learn* Spring Boot, not shipping it as-is. Read `LEARNING_GUIDE.md` at the repo root for the full roadmap and conventions. Applied to every prompt in this repo:

- **Explain simply.** Use plain language and concrete analogies (the guide's restaurant analogy — Controller/Service/Repository/Entity/DTO) before or alongside any code. Don't assume familiarity with Spring jargon.
- **But write senior-quality code.** Package-by-feature structure, thin controllers, business logic in the Service layer, DTOs (never expose Entities directly), constructor injection, centralized exception handling via `@RestControllerAdvice`. See `LEARNING_GUIDE.md` for the full rules and naming conventions.
- **Follow the build order per feature**: Entity → Repository → DTO → Service (interface + impl) → Controller → Validation → Exception handling → Tests. Don't skip ahead or introduce a later step's concern early.
- **Follow the feature order**: Student → Teacher → Course → Enrollment → Grades/Attendance → Security. Don't jump to a later feature before earlier ones are solid, unless the user asks to.
- When introducing a new concept (e.g. `@RestControllerAdvice`, JPA relationships, Bean Validation), briefly say *why* it exists, not just what to type.

## Build, run, and test

Use the Maven wrapper (`mvnw`) rather than a system-installed Maven.

```bash
cp .env.example .env             # first time only — Postgres container credentials
docker compose up -d             # start Postgres
docker compose down              # stop Postgres

./mvnw spring-boot:run          # run the application
./mvnw test                     # run all tests
./mvnw test -Dtest=ClassName    # run a single test class
./mvnw test -Dtest=ClassName#methodName   # run a single test method
./mvnw clean package            # build the jar (output in target/)
./mvnw clean verify             # build + run tests
```

## Tech stack

- Java 17 (compile target; builds fine on newer JDKs, e.g. 26 — Lombok is registered explicitly as an annotation processor in `pom.xml` because JDK 23+ stopped running classpath processors automatically)
- Spring Boot 4.1.1 (via `spring-boot-starter-parent`)
- Web MVC, Spring Security (stateless JWT), Spring Data JPA, Flyway, PostgreSQL, Redis, Bean Validation, Mail, springdoc, OpenPDF, Lombok; JUnit, Mockito and Testcontainers for tests. `pom.xml` is the authority.
- Build tool: Maven (wrapper committed at `./mvnw` / `./mvnw.cmd`)

## Code structure

- Base package: `school_management_system.com.school_management_system`, one package per feature (controller, service interface and implementation, entity, repository, DTOs, exceptions); shared code in `common`
  - Main source: `src/main/java/school_management_system/com/school_management_system/`
  - Test source: `src/test/java/school_management_system/com/school_management_system/` (whole-application tests at the top level, helpers in `support`)
  - Application entry point: `SchoolManagementSystemApplication.java`
- Configuration: `application.properties`, `application-prod.properties`, and the ignored `application-local.properties`
- Database changes: add a new Flyway migration; never edit an applied one

## Database schema diagram

`schema.dbml` at the repo root tracks the full DB schema (tables + relationships) for visualization in a DBML ER diagram tool. Whenever a migration in `src/main/resources/db/migration/` adds/changes a table or a relationship, update `schema.dbml` to match in the same change.

## API documentation (Postman + Swagger)

Two things track the API surface, and they're kept in sync differently:

- **Postman** (`postman/school-management-system.postman_collection.json`) is a static file that must be hand-edited. Whenever an endpoint is added or its request/response shape changes (new field, new path, new error case), update this collection to match in the same change — add a new request item for new endpoints, and update existing request bodies/URLs when a DTO or route changes.
- **Swagger / OpenAPI** (`springdoc-openapi`, configured in `OpenApiConfig`) is generated automatically from the controllers and DTOs at runtime — reachable at `/swagger-ui/index.html` and `/v3/api-docs`. New or changed routes show up with no manual step. The only thing worth doing by hand is adding `@Schema`/`@Operation` annotations when a field or endpoint's purpose isn't obvious from its name — that's a documentation-quality nicety, not something that can go "out of sync" like Postman can.

## Notes on `pom.xml`

The POM contains empty overrides for `<license>`, `<developers>`, and `<scm>`. These are intentional — Maven inherits these elements from the parent POM (`spring-boot-starter-parent`), and the empty overrides suppress that inheritance. Don't "clean these up" by removing them unless actually replacing the parent POM.
