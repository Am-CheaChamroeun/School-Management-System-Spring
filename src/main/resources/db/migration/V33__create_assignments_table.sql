CREATE TABLE assignments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subject_id BIGINT NOT NULL REFERENCES subjects(id),
    teacher_id BIGINT NOT NULL REFERENCES teachers(id),
    title VARCHAR(255) NOT NULL,
    description VARCHAR(2000),
    due_date DATE NOT NULL
);
