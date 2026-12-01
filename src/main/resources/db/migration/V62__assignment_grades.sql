-- Remembers which grade was made from which submission, so sending the same
-- marks again updates that grade instead of adding a second one.
CREATE TABLE assignment_grades (
    id BIGSERIAL PRIMARY KEY,
    submission_id BIGINT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
    grade_id BIGINT NOT NULL REFERENCES grades(id) ON DELETE CASCADE,
    source_score NUMERIC(8, 2) NOT NULL,
    synced_by BIGINT,
    synced_at TIMESTAMP NOT NULL,
    CONSTRAINT assignment_grades_submission_uq UNIQUE (submission_id),
    CONSTRAINT assignment_grades_grade_uq UNIQUE (grade_id)
);
