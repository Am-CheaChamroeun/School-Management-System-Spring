CREATE TABLE leave_requests (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    requester_role VARCHAR(20) NOT NULL,
    student_id BIGINT REFERENCES students(id),
    teacher_id BIGINT REFERENCES teachers(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reviewer_user_id BIGINT REFERENCES users(id),
    review_note VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    decided_at TIMESTAMP,
    CONSTRAINT leave_requests_requester_check CHECK (
        (student_id IS NOT NULL AND teacher_id IS NULL)
        OR (student_id IS NULL AND teacher_id IS NOT NULL)
    )
);
