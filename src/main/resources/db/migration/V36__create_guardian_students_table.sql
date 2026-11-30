CREATE TABLE guardian_students (
    guardian_id BIGINT NOT NULL REFERENCES guardians(id),
    student_id BIGINT NOT NULL REFERENCES students(id),
    PRIMARY KEY (guardian_id, student_id)
);
