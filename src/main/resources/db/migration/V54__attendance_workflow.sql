-- Attendance change history, correction requests, alert rules. New tables only.

-- One row: the school's attendance rules.
CREATE TABLE attendance_policy (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    notify_on_absence BOOLEAN NOT NULL,
    -- NULL switches an alert or limit off.
    absence_threshold INTEGER CHECK (absence_threshold > 0),
    late_threshold INTEGER CHECK (late_threshold > 0),
    teacher_edit_window_days INTEGER CHECK (teacher_edit_window_days >= 0)
);
INSERT INTO attendance_policy (id, notify_on_absence, absence_threshold, late_threshold) VALUES (1, TRUE, 5, 5);

-- No foreign key to attendances: the history outlives a deleted record.
CREATE TABLE attendance_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    attendance_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL,
    old_date DATE,
    new_date DATE,
    old_status VARCHAR(20),
    new_status VARCHAR(20),
    reason VARCHAR(500),
    changed_by BIGINT REFERENCES users(id),
    changed_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_attendance_history_attendance ON attendance_history (attendance_id);

CREATE TABLE attendance_corrections (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    attendance_id BIGINT REFERENCES attendances(id) ON DELETE SET NULL,
    enrollment_id BIGINT NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    attendance_date DATE NOT NULL,
    status_at_request VARCHAR(20) NOT NULL,
    requested_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    requested_by BIGINT NOT NULL REFERENCES users(id),
    requested_by_role VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    reviewed_by BIGINT REFERENCES users(id),
    review_note VARCHAR(500),
    decided_at TIMESTAMP,
    CONSTRAINT attendance_corrections_status_check
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);
CREATE UNIQUE INDEX attendance_corrections_pending_uq ON attendance_corrections (attendance_id)
    WHERE status = 'PENDING';
CREATE INDEX idx_attendance_corrections_status ON attendance_corrections (status);
CREATE INDEX idx_attendance_corrections_enrollment ON attendance_corrections (enrollment_id);

-- Remembers which alerts went out, so each is sent once.
CREATE TABLE attendance_alerts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    type VARCHAR(30) NOT NULL,
    reference_key VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT attendance_alerts_once_uq UNIQUE (student_id, type, reference_key)
);
