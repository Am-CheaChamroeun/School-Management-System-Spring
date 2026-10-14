I'll look at the uncommitted changes to understand the Teacher-Subject relationship code, then explain it simply.

  Read 4 files, ran 1 shell command

⏺ Let's use a simple analogy: think of Teachers and Subjects like kids and after-school clubs. One kid can join many clubs (Math Club, Art Club). One club can have many kids. Nobody "belongs" only to one — it's many-to-many. That's exactly the relationship you just built between Teacher and Subject.

  1. The "sign-up sheet" table (the migration)

  V7__create_teacher_subjects_table.sql:
  CREATE TABLE teacher_subjects (
      teacher_id BIGINT NOT NULL REFERENCES teachers(id),
      subject_id BIGINT NOT NULL REFERENCES subjects(id),
      PRIMARY KEY (teacher_id, subject_id)
  );
  Databases can't directly say "this teacher teaches these subjects" — tables only hold rows. So you make a middle table that's just a list of pairs: "Teacher #3 + Subject #7", "Teacher #3 + Subject #9", "Teacher #5 + Subject #7"... Like a sign-up sheet on a wall where kids write their name next to the club they joined.

  2. Teacher.java — the "owning" side

  @ManyToMany
  @JoinTable(
      name = "teacher_subjects",
      joinColumns = @JoinColumn(name = "teacher_id"),
      inverseJoinColumns = @JoinColumn(name = "subject_id")
  )
  private Set<Subject> subjects = new HashSet<>();
  This tells Spring/Hibernate: "When you save a Teacher's subjects, write rows into the teacher_subjects sign-up sheet." This side is called the owner because it's the one that actually controls writing to that sign-up sheet.

  3. Subject.java — the "mirror" side

  @ManyToMany(mappedBy = "subjects")
  private Set<Teacher> teachers = new HashSet<>();
  mappedBy = "subjects" means: "Don't make your own sign-up sheet — just look at the same teacher_subjects sheet Teacher is already using, and show me it from the other direction." This side never writes to the table, it just reads it backwards (which teachers picked me).

  4. Why not just return the Entity? → Summary DTOs

  SubjectSummary and TeacherSummary are tiny "name tag" classes — just id + a name, nothing else:

  // in teacher/SubjectSummary.java
  private Long id;
  private String name;

  Why bother, instead of returning the full Teacher/Subject objects? Two reasons, like a kid explaining a party invite list:
  - Avoid an infinite loop: Teacher has subjects, each Subject has teachers, each of those teachers has subjects again... forever. A "name tag" only has id+name, so it stops the loop cold.
  - Don't overshare: the person asking "which subjects does this teacher teach?" doesn't need the subject's credits, code, etc. — just enough to recognize it.

  This is the same DTO principle from LEARNING_GUIDE.md: never hand out the raw Entity, only the parts the caller needs.

  5. Assigning subjects to a teacher — the actual feature

  Request DTO (AssignSubjectsRequest.java):
  @NotEmpty(message = "subjectIds must not be empty")
  private List<Long> subjectIds;
  This is the shape of what a client sends: just a list of subject IDs, e.g. {"subjectIds": [1, 3, 5]} — "please make this teacher teach subjects 1, 3, and 5."

  Controller (TeacherController.java:52-55):
  @PutMapping("/{id}/subjects")
  public TeacherResponse assignSubjects(@PathVariable Long id, @Valid @RequestBody AssignSubjectsRequest request) {
      return teacherService.assignSubjects(id, request.getSubjectIds());
  }
  This is the "front desk" — a PUT to /teachers/5/subjects with that JSON body. It just forwards the work to the Service (thin controller, per your project's rules).

  Service (TeacherServiceImpl.java, assignSubjects):
  Teacher teacher = teacherRepository.findById(teacherId)
          .orElseThrow(() -> new TeacherNotFoundException(teacherId));

  Set<Subject> subjects = subjectIds.stream()
          .map(subjectId -> subjectRepository.findById(subjectId)
                  .orElseThrow(() -> new SubjectNotFoundException(subjectId)))
          .collect(Collectors.toSet());

  teacher.setSubjects(subjects);
  Teacher saved = teacherRepository.save(teacher);
  return toResponse(saved);
  Step by step, like a recipe:
  1. Find the teacher (or complain loudly if they don't exist).
  2. Look up each subject ID the client sent, turning IDs into real Subject objects (or complain if one doesn't exist).
  3. Replace the teacher's whole subject set with this new one (setSubjects overwrites — it's not "add", it's "this is now the full list").
  4. Save → Hibernate automatically rewrites the rows in teacher_subjects to match.
  5. Convert back to a TeacherResponse (with the subject name-tags attached) to
3. Replace the teacher's whole subject set with this new one (setSubjects overwrites — it's not "add", it's "this is now the full list").
4. Save → Hibernate automatically rewrites the rows in teacher_subjects to match.
5. Convert back to a TeacherResponse (with the subject name-tags attached) to send back.

The full round trip

PUT /teachers/5/subjects {"subjectIds":[1,3]} → controller hands IDs to service → service loads Teacher #5 and Subjects #1 and #3 → sets the relationship in memory → saves → Hibernate deletes old rows / inserts new rows in teacher_subjects → response comes back with teacher.subjects = [{1,"Math"},{3,"Art"}].

And it works the same backwards: ask for Subject #1, and SubjectServiceImpl maps subject.getTeachers() into a list of TeacherSummary, telling you every teacher signed up for Math.

One small thing I noticed while reading — TeacherService.java and TeacherServiceImpl.java picked up some stray indentation (extra leading spaces on several lines) in this diff, probably from an auto-formatter. Not a functional bug, just worth a cleanup pass before you commit if you want tidy history.
Tip: Use /btw to ask a quick side question without interrupting Claude's current work

=======

Here's what each piece of that snippet does, in plain terms:

  (...) — "update which subjects this teacher teaches"

  This is the actual worker behind PUT /teachers/{id}/subjects. Think of it like updating a kid's club sign-up sheet:

  Teacher teacher = teacherRepository.findById(teacherId)
          .orElseThrow(() -> new TeacherNotFoundException(teacherId));
  Step 1 — find the teacher. "Does Teacher #5 even exist?" If not, throw a clear error instead of crashing mysteriously later.

  Set<Subject> subjects = subjectIds.stream()
          .map(subjectId -> subjectRepository.findById(subjectId)
                  .orElseThrow(() -> new SubjectNotFoundException(subjectId)))
          .collect(Collectors.toSet());
  Step 2 — turn the raw numbers into real Subjects. The client only sent you a list of plain IDs like [1, 3, 5] — just numbers, no useful info. This line looks each one up in the database and either finds the real Subject row, or throws an error if someone typo'd an ID that doesn't exist (e.g. subject #999). At the end you have a Set<Subject> — actual Subject objects, not just numbers.

  teacher.setSubjects(subjects);
  Teacher saved = teacherRepository.save(teacher);
  Step 3 — attach them and save. This replaces the teacher's entire subject list with the new one, then saves. Because of the @ManyToMany/@JoinTable mapping on Teacher, Hibernate automatically rewrites the rows in the teacher_subjects sign-up-sheet table to match — deleting old pairs, inserting new ones. You never write that SQL yourself.

  return toResponse(saved);
  Step 4 — hand back a clean response, not the raw database entity.

  toResponse(...) — "convert the database object into something safe to send back"

  This is the Entity → DTO translation step your project always does (never expose the raw Teacher entity straight to the client).

  TeacherResponse response = new TeacherResponse();
  response.setId(teacher.getId());
TeacherResponse response = new TeacherResponse();
response.setId(teacher.getId());
response.setFirstName(teacher.getFirstName());
...
Copies the plain fields over one by one — nothing fancy, just id/name/email/phone.

response.setSubjects(
        teacher.getSubjects().stream()
                .map(s -> new SubjectSummary(s.getId(), s.getName()))
                .toList());
This is the important part for your relationship: it takes the teacher's actual Set<Subject> (full entities, each of which also has a list of teachers inside it — remember the infinite-loop risk from before) and converts each one into a tiny SubjectSummary ({id, name} only). That's what breaks the loop and keeps the JSON response small and clean.

In short: assignSubjects is the "write" operation — it updates the relationship in the database. toResponse is the "read/display" operation — it takes whatever the database now looks like and packages it into a safe, flat shape to send back to whoever called the API. Every create/update method in this class ends by calling toResponse so the client always gets the same consistent JSON shape back.


==========

what is userPrincipal, CustomerUserdetailsService do?
