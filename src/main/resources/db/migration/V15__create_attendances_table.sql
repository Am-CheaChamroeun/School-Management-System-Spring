CREATE TABLE attendances (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    enrollment_id BIGINT NOT NULL REFERENCES enrollments(id),
    attendance_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    UNIQUE (enrollment_id, attendance_date)
);
