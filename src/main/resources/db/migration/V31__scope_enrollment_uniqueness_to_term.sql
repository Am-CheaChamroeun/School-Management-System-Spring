-- The old (student_id, subject_id) uniqueness meant a student could only ever
-- enroll in a subject once, period - that breaks the moment terms exist,
-- since re-taking a subject next term is completely normal. Scope uniqueness
-- to (student_id, subject_id, term_id) instead.
ALTER TABLE enrollments DROP CONSTRAINT enrollments_student_id_subject_id_key;
ALTER TABLE enrollments ADD CONSTRAINT enrollments_student_subject_term_key UNIQUE (student_id, subject_id, term_id);
