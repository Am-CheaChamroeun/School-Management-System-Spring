# Learning Guide: Building a School Management System (Senior-Style, Explained Simply)

This is your roadmap. It explains **how a senior developer would structure this project**, but using simple words and analogies so it's easy to learn from.

## 1. The Big Picture — Think of a Restaurant

A clean Spring Boot app has layers, just like a restaurant has jobs:

| Restaurant | Spring Boot | Job |
|---|---|---|
| Customer | Postman / Browser | Asks for something |
| Waiter | **Controller** | Takes the request, doesn't cook anything itself |
| Chef | **Service** | Does the actual thinking/work/rules |
| Pantry & Fridge | **Repository** | Gets/saves raw ingredients (data) from storage |
| Ingredient | **Entity** | The raw data shape as stored in the database |
| Plated dish | **DTO** (Data Transfer Object) | The nice version you actually show the customer |

**Rule:** the waiter (Controller) never goes into the fridge (database) directly. The chef (Service) never talks to the customer directly. Each layer only talks to the layer next to it. This is why the code stays clean — every file has ONE job.

## 2. Package Structure (package-by-feature, not by layer)

Beginners often organize by layer (`controllers/`, `services/`, `repositories/` folders each holding everything). Seniors usually organize **by feature**, so everything about one topic lives together — easier to find, easier to delete/change later.

```
school_management_system/
├── student/
│   ├── Student.java              (Entity — the database shape)
│   ├── StudentDto.java           (What the API shows/accepts)
│   ├── StudentController.java    (The "waiter")
│   ├── StudentService.java       (The "chef" — interface)
│   ├── StudentServiceImpl.java   (The chef's actual recipe)
│   └── StudentRepository.java    (The "pantry" — talks to DB)
├── course/
│   └── ... same pattern ...
├── common/
│   ├── exception/                (Shared error handling)
│   └── config/                   (Shared app-wide settings)
└── SchoolManagementSystemApplication.java
```

Each feature folder is a **mini vertical slice** — you can open the `student/` folder and see the entire student feature, top to bottom, without hunting through 5 other folders.

## 3. The Build Order (do it in this order — each step only needs what came before)

1. **Entity** — describe what a Student *is* (id, name, email, dateOfBirth...). This maps to a database table.
2. **Repository** — one line, extends `JpaRepository<Student, Long>`. Spring gives you save/find/delete for free.
3. **DTO** — the shape you actually want the outside world to see (e.g., hide internal fields, reshape dates).
4. **Service (interface + impl)** — the real logic: "before saving a student, check the email isn't already used."
5. **Controller** — the thin layer that turns HTTP requests into service calls and returns responses.
6. **Validation** — add `@NotBlank`, `@Email`, etc. on the DTO so bad data is rejected before it reaches your logic.
7. **Exception handling** — one shared `@RestControllerAdvice` class that turns errors into clean JSON responses instead of ugly stack traces.
8. **Tests** — write a test for the Service (the real logic) and a test for the Controller (the API contract).

Repeat this same 8-step recipe for every new feature (Course, Teacher, Enrollment...). Once you've done it once, the rest is copy-the-pattern, not "figure it out again."

## 4. Rules That Keep the Code Clean

- **Controllers stay thin.** No `if` logic, no database calls. Just: receive request → call service → return response.
- **Never return Entities directly from a Controller.** Always convert to a DTO first. (Reason: Entities often carry internal/DB-only fields and can accidentally expose too much, or break if you rename a DB column.)
- **Service layer owns the business rules.** "A student can't enroll in more than 6 courses" belongs in the Service, not the Controller and not the Repository.
- **One reason to change per class.** If a class handles emailing AND saving students, split it. Ask: "what's the one job of this file?"
- **Constructor injection, not field injection.** Use a constructor to receive dependencies (Lombok's `@RequiredArgsConstructor` makes this a one-liner). This makes classes easier to test.
- **Use interfaces for Services** (`StudentService` + `StudentServiceImpl`). This is optional-but-common in senior codebases — it lets you swap implementations and makes testing easier (you can mock the interface).

## 5. Naming Conventions (so anyone can predict a filename)

- Entity: `Student`
- Repository: `StudentRepository`
- Service interface: `StudentService`, implementation: `StudentServiceImpl`
- Controller: `StudentController`
- DTOs: `StudentRequest` (data coming IN) / `StudentResponse` (data going OUT) — splitting request vs response is a common senior touch once your API grows past simple CRUD.
- Custom exceptions: `StudentNotFoundException`

## 6. Things to Avoid (common beginner traps)

- ❌ Putting `@Autowired` on fields — use constructor injection instead.
- ❌ One giant `UtilsController` or `MainService` that does everything.
- ❌ Business logic inside the Controller.
- ❌ Returning raw Entities from the API.
- ❌ Catching exceptions everywhere by hand instead of one central `@RestControllerAdvice`.
- ❌ Hardcoding database URLs/passwords in `application.properties` — use environment variables once you're past pure learning.

## 7. Suggested Learning Path (features in order of growing difficulty)

1. Student — plain CRUD (learn the whole pattern once)
2. Teacher — plain CRUD (repeat the pattern, build muscle memory)
3. Course — CRUD + a relationship to Teacher (one-to-many)
4. Enrollment — connects Student ↔ Course (many-to-many, the first "real" relationship challenge)
5. Grades/Attendance — logic-heavy feature (this is where the Service layer really earns its keep)
6. Authentication (Spring Security) — once the core CRUD features feel natural

Work through these one at a time. Don't start Course until Student feels easy — the goal is that the *pattern* becomes automatic, not just that one feature works.
