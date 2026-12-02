# Manual Tasks

Only tasks that are genuinely unfinished.

| # | Priority | Task | Why | Commands / URL | Expected result |
|---|---|---|---|---|---|
| 1 | High | Run the full build | Only an offline reduced build ran here; Actuator tests (3) and the packaged jar were not run | `./mvnw clean verify` | BUILD SUCCESS, 553 tests, 0 failures |
| 2 | High | Check the jar | `scripts/check-jar.sh` needs the real executable jar | `bash scripts/check-jar.sh` | script reports OK |
| 3 | High | Review and commit the source fix and doc edits | 406 instead of 500 for the receipt endpoint, plus docs. Not committed (needs your approval) | `git status`, `git diff`, commit on a branch | 2 Java files and docs changed |
| 4 | High | Confirm GitHub Actions on `main` | Not checked | https://github.com/Am-CheaChamroeun/School-Management-System-Spring/actions | Green run |
| 5 | Medium | Image 19: containers | Docker not available here | `cp .env.example .env && docker compose up -d && docker compose ps` | Services healthy; capture; save as `screenshots/engineering/sms-engineering-03-docker-containers.webp` |
| 6 | Medium | Image 20: Actuator or CI | Not available here | `curl localhost:8080/actuator/health` (app running) or the Actions run page | `UP` or green run |
| 7 | Medium | Image 17: Swagger | No browser reached the app here | run with `PUBLIC_API_DOCS=true`, open http://localhost:8080/swagger-ui/index.html | Endpoint groups visible; save as `sms-api-01-swagger-overview.webp` |
| 8 | Medium | Image 18: Postman | Needs the Postman app | import `postman/school-management-system.postman_collection.json`, run a workflow | Passing requests |
| 9 | Medium | Dependency check | No network here | `./mvnw org.owasp:dependency-check-maven:check` (or Dependabot alerts) | No unresolved high findings |
| 10 | Low | Cloudinary upload | Needs your approval and account | see CLOUDINARY_ASSETS.md | Fill the public IDs |
| 11 | Low | Run year rollover live | Execution only covered by automated tests | demo DB, `POST /api/rollover/execute` | Students promoted or graduated |

Convert a PNG to WebP with `magick in.png out.webp`.
