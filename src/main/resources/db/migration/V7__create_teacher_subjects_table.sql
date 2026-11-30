CREATE TABLE teacher_subjects (
    teacher_id BIGINT NOT NULL REFERENCES teachers(id),
    subject_id BIGINT NOT NULL REFERENCES subjects(id),
    PRIMARY KEY (teacher_id, subject_id)
);
