CREATE TABLE enrollments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    subject_id BIGINT NOT NULL REFERENCES subjects(id),
    enrolled_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    UNIQUE (student_id, subject_id)
);
