CREATE TABLE check_ins (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    requester_role VARCHAR(20) NOT NULL,
    student_id BIGINT REFERENCES students(id),
    teacher_id BIGINT REFERENCES teachers(id),
    check_in_time TIMESTAMP NOT NULL,
    check_in_ip_address VARCHAR(45) NOT NULL,
    check_out_time TIMESTAMP,
    check_out_ip_address VARCHAR(45),
    CONSTRAINT check_ins_requester_check CHECK (
        (student_id IS NOT NULL AND teacher_id IS NULL)
        OR (student_id IS NULL AND teacher_id IS NOT NULL)
    )
);
