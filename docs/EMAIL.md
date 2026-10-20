Here's the roadmap, mirroring how Timetable grew — infra first, then the smallest possible slice, with room to add more triggers later.

Scope for the first pass: one trigger — notify a student by email when a grade is posted. (Attendance alerts, timetable-change notices, etc. can follow the same pattern later; no need to build all of them at once.)

The new concepts this introduces

Unlike everything built so far, a notification doesn't happen in the request/response cycle — it happens after a grade is successfully saved, on a separate thread, and its failure (mail server down) must never affect the original API response. That's genuinely different from every validation rule you've written, which all happen before the response and can reject it.

Build order

┌───────────┬─────────────────────────────────────────────────────────────┬─────────────────────────────────────────┐
│   Step    │                            What                             │                   Why                   │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│           │ Add a mailpit service to docker-compose.yml (SMTP on 1025,  │                                         │ Mailpit is Mock Server
│ 1. Infra  │ web UI on 8025). Add spring-boot-starter-mail to pom.xml.   │ Same pattern as Postgres/Redis — a real │
│           │ Configure spring.mail.host=localhost / port=1025 in         │  local dependency, not a mock.          │ Gmail real gmail
│           │ application.properties (no secret, like Redis).             │                                         │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│           │                                                             │ By default, @Async methods do nothing   │
│ 2. Enable │ @EnableAsync on a config class.                             │ special — Spring has to be told to      │
│  async    │                                                             │ actually hand them to a separate thread │
│           │                                                             │  pool.                                  │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│           │                                                             │ Decouples "a grade was posted" from     │
│ 3. Event  │ GradePostedEvent — a plain object carrying just what the    │ "someone wants to email about it" —     │
│           │ email needs: student's email, name, subject name, score.    │ GradeServiceImpl doesn't need to know   │
│           │                                                             │ notifications exist at all.             │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│ 4.        │ Inject ApplicationEventPublisher into GradeServiceImpl;     │ One line added to existing code — the   │
│ Publish   │ publish the event right after gradeRepository.save(...)     │ Service's job stays "save the grade,"   │
│           │ succeeds.                                                   │ not "and also send mail."               │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│ 5. Email  │ EmailService/EmailServiceImpl wrapping Spring's             │ Keeps the actual SMTP mechanics out of  │
│ sending   │ JavaMailSender — same interface/impl pattern as every other │ the listener.                           │
│           │  Service in this project.                                   │                                         │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│ 6.        │ GradeNotificationListener with an @EventListener @Async     │ This is where the two new concepts      │
│ Listener  │ method that receives GradePostedEvent and calls             │ (events + async) actually meet.         │
│           │ EmailService.                                               │                                         │
├───────────┼─────────────────────────────────────────────────────────────┼─────────────────────────────────────────┤
│           │ Create a grade via the API, open Mailpit's web UI at        │ Same "prove it with a real thing"       │
│ 7. Verify │ localhost:8025, see the email land there — no real inbox    │ instinct as the Redis/Testcontainers    │
│           │ involved.                                                   │ work.                                   │
└───────────┴─────────────────────────────────────────────────────────────┴─────────────────────────────────────────┘

Deliberately deferred: automated tests for this (there's a real tool for it — GreenMail, or Testcontainers' mail-server support — but that's its own can of worms, worth doing only once the feature itself works, same as we did with Timetable).


========
Test

Yes — complete and verified. Here's how to test it yourself, hands-on:

1. Start everything
docker compose up -d       # postgres, redis, mailpit
./mvnw spring-boot:run     # the app

2. Log in to get a token (Postman: "Auth" folder → "Login", or curl):
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@school.local","password":"changeme"}'
Copy the accessToken from the response.

3. Find an existing enrollment to attach a grade to (Postman: "Enrollments" → "Get All Enrollments", or GET /api/enrollments?page=1&size=5 with the token). Grab any id from the results.

4. Create a grade for that enrollment — this is the trigger:
curl -X POST http://localhost:8080/api/grades \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <paste your token>" \
  -d '{"enrollmentId":3,"examType":"MIDTERM","score":92,"examDate":"2026-10-01"}'
(Or just use Postman's "Grades" → "Create Grade" request, swapping in a real enrollmentId.)

5. Open Mailpit at http://localhost:8025 in your browser. Within a few seconds, you should see a new email: subject "New grade posted: <subject name>", addressed to that student's email, with the score/letter grade/date in the body.

Automated check (no manual steps, just confirms everything still compiles and behaves correctly):
./mvnw test
Should show Tests run: 106, Failures: 0. The three test classes specific to this feature are GradeServiceImplTest (the event gets published correctly), EmailServiceImplTest (the mail wrapper sends correctly), and GradeNotificationListenerTest (the listener builds the right email content) — all under mocks, no real Mailpit needed for those.

Want to try step 4 yourself and see it land in Mailpit?
