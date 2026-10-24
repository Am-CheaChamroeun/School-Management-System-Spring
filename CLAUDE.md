# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

This is a freshly-generated Spring Boot skeleton (Spring Initializr) for a "school management system." There is no business logic yet — only the generated application entry point, an empty `application.properties`, and the default placeholder test. When implementing features, you are establishing the architecture from scratch; there are no existing patterns (controllers, entities, services, repositories) to conform to yet, so ask the user about their intended structure/stack (e.g. web layer, persistence, security) before assuming one.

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
- Dependencies currently declared: `spring-boot-starter` (core), `spring-boot-starter-data-jpa`, `postgresql` (JDBC driver, runtime scope), and `spring-boot-starter-test` (test scope) — no web (`spring-boot-starter-web`) or security starter has been added yet.
- Build tool: Maven (wrapper committed at `./mvnw` / `./mvnw.cmd`)

## Code structure

- Base package: `school_management_system.com.school_management_system`
  - Main source: `src/main/java/school_management_system/com/school_management_system/`
  - Test source: `src/test/java/school_management_system/com/school_management_system/`
  - Application entry point: `SchoolManagementSystemApplication.java`
- Configuration: `src/main/resources/application.properties` (currently only sets `spring.application.name`)

## Database schema diagram

`schema.dbml` at the repo root tracks the full DB schema (tables + relationships) for visualization in a DBML ER diagram tool. Whenever a migration in `src/main/resources/db/migration/` adds/changes a table or a relationship, update `schema.dbml` to match in the same change.

## API documentation (Postman + Swagger)

Two things track the API surface, and they're kept in sync differently:

- **Postman** (`postman/school-management-system.postman_collection.json`) is a static file that must be hand-edited. Whenever an endpoint is added or its request/response shape changes (new field, new path, new error case), update this collection to match in the same change — add a new request item for new endpoints, and update existing request bodies/URLs when a DTO or route changes.
- **Swagger / OpenAPI** (`springdoc-openapi`, configured in `OpenApiConfig`) is generated automatically from the controllers and DTOs at runtime — reachable at `/swagger-ui/index.html` and `/v3/api-docs`. New or changed routes show up with no manual step. The only thing worth doing by hand is adding `@Schema`/`@Operation` annotations when a field or endpoint's purpose isn't obvious from its name — that's a documentation-quality nicety, not something that can go "out of sync" like Postman can.

## Notes on `pom.xml`

The POM contains empty overrides for `<license>`, `<developers>`, and `<scm>`. These are intentional — Maven inherits these elements from the parent POM (`spring-boot-starter-parent`), and the empty overrides suppress that inheritance. Don't "clean these up" by removing them unless actually replacing the parent POM.
