CREATE TABLE grades (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    enrollment_id BIGINT NOT NULL REFERENCES enrollments(id),
    exam_type VARCHAR(20) NOT NULL,
    score INTEGER NOT NULL,
    exam_date DATE NOT NULL
);
