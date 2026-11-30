CREATE TABLE absence_excuses (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    guardian_id BIGINT NOT NULL REFERENCES guardians(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reviewer_user_id BIGINT REFERENCES users(id),
    review_note VARCHAR(500),
    excused_attendance_count INTEGER,
    created_at TIMESTAMP NOT NULL,
    decided_at TIMESTAMP
);
