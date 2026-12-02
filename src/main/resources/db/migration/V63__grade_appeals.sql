-- A student's request to have a published grade looked at again. An appeal never
-- changes a grade; corrections go through the grade workflow. grade_id has no
-- foreign key so the appeal survives if a returned draft grade is later deleted.
CREATE TABLE grade_appeals (
    id BIGSERIAL PRIMARY KEY,
    grade_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    requested_by BIGINT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    decision_note VARCHAR(1000),
    decided_by BIGINT,
    decided_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT grade_appeals_status_check CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'))
);
CREATE UNIQUE INDEX grade_appeals_one_pending_uq ON grade_appeals (grade_id) WHERE status = 'PENDING';
CREATE INDEX grade_appeals_student_idx ON grade_appeals (student_id);
CREATE INDEX grade_appeals_status_idx ON grade_appeals (status);
