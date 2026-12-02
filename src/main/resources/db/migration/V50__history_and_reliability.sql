-- Audit M11, M12, M15.

-- Remember which classroom a student belonged to when a record was made.
-- Older rows can only be backfilled with the student's classroom at migration time.
ALTER TABLE attendances ADD COLUMN class_room_id BIGINT REFERENCES class_rooms(id) ON DELETE SET NULL;
ALTER TABLE grades ADD COLUMN class_room_id BIGINT REFERENCES class_rooms(id) ON DELETE SET NULL;
UPDATE attendances a SET class_room_id = s.class_room_id
FROM enrollments e JOIN students s ON s.id = e.student_id WHERE e.id = a.enrollment_id;
UPDATE grades g SET class_room_id = s.class_room_id
FROM enrollments e JOIN students s ON s.id = e.student_id WHERE e.id = g.enrollment_id;
CREATE INDEX idx_attendances_class_room_date ON attendances (class_room_id, attendance_date);
CREATE INDEX idx_grades_class_room ON grades (class_room_id);

-- One rollover outcome per student per cycle, so a plan cannot be applied twice.
CREATE TABLE rollover_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    cycle VARCHAR(100) NOT NULL,
    from_class_room_id BIGINT REFERENCES class_rooms(id) ON DELETE SET NULL,
    to_class_room_id BIGINT REFERENCES class_rooms(id) ON DELETE SET NULL,
    outcome VARCHAR(20) NOT NULL,
    executed_by BIGINT REFERENCES users(id),
    executed_at TIMESTAMP NOT NULL,
    CONSTRAINT rollover_records_student_cycle_uq UNIQUE (student_id, cycle)
);

-- Emails waiting to be sent, with retry. Never used for password reset tokens.
CREATE TABLE email_outbox (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    body VARCHAR(4000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP NOT NULL,
    last_error VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    sent_at TIMESTAMP
);
CREATE INDEX idx_email_outbox_due ON email_outbox (next_attempt_at) WHERE status IN ('PENDING', 'SENDING');
