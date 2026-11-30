-- Grade review workflow, correction history, grading scales and assessment weights.
-- Existing grades were visible to students, so they become PUBLISHED. Scores are not changed.

CREATE TABLE grading_scales (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- NULL for the scale used when a year has none of its own.
    academic_year_id BIGINT REFERENCES academic_years(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL
);
CREATE UNIQUE INDEX grading_scales_year_uq ON grading_scales (coalesce(academic_year_id, 0));

CREATE TABLE grade_bands (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    grading_scale_id BIGINT NOT NULL REFERENCES grading_scales(id) ON DELETE CASCADE,
    letter VARCHAR(5) NOT NULL,
    min_score INTEGER NOT NULL CHECK (min_score BETWEEN 0 AND 100),
    grade_point NUMERIC(3, 2) NOT NULL CHECK (grade_point >= 0),
    CONSTRAINT grade_bands_min_score_uq UNIQUE (grading_scale_id, min_score),
    CONSTRAINT grade_bands_letter_uq UNIQUE (grading_scale_id, letter)
);

INSERT INTO grading_scales (academic_year_id, name) VALUES (NULL, 'Default');
INSERT INTO grade_bands (grading_scale_id, letter, min_score, grade_point)
SELECT s.id, b.letter, b.min_score, b.grade_point
FROM grading_scales s,
     (VALUES ('A', 90, 4.00), ('B', 80, 3.00), ('C', 70, 2.00), ('D', 60, 1.00), ('F', 0, 0.00))
         AS b(letter, min_score, grade_point);

CREATE TABLE assessment_weights (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    term_id BIGINT NOT NULL REFERENCES terms(id) ON DELETE CASCADE,
    -- NULL applies to every subject of the term without weights of its own.
    subject_id BIGINT REFERENCES subjects(id) ON DELETE CASCADE,
    exam_type VARCHAR(20) NOT NULL,
    weight NUMERIC(5, 2) NOT NULL CHECK (weight > 0 AND weight <= 100)
);
CREATE UNIQUE INDEX assessment_weights_uq ON assessment_weights (term_id, coalesce(subject_id, 0), exam_type);

ALTER TABLE grades
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    ADD COLUMN published_at TIMESTAMP,
    ADD COLUMN published_by BIGINT REFERENCES users(id),
    -- Fixed at publication, so changing a scale later does not rewrite old results.
    ADD COLUMN letter_grade VARCHAR(5),
    ADD COLUMN grade_point NUMERIC(3, 2),
    ADD CONSTRAINT grades_status_check CHECK (status IN ('DRAFT', 'SUBMITTED', 'PUBLISHED', 'LOCKED'));
CREATE INDEX idx_grades_unpublished ON grades (status) WHERE status IN ('DRAFT', 'SUBMITTED');

UPDATE grades SET
    letter_grade = CASE WHEN score >= 90 THEN 'A' WHEN score >= 80 THEN 'B' WHEN score >= 70 THEN 'C'
                        WHEN score >= 60 THEN 'D' ELSE 'F' END,
    grade_point = CASE WHEN score >= 90 THEN 4.00 WHEN score >= 80 THEN 3.00 WHEN score >= 70 THEN 2.00
                       WHEN score >= 60 THEN 1.00 ELSE 0.00 END
WHERE score IS NOT NULL;

-- No foreign keys to grades or enrollments: the history outlives a deleted draft.
CREATE TABLE grade_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    grade_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL,
    old_score INTEGER,
    new_score INTEGER,
    old_status VARCHAR(20),
    new_status VARCHAR(20),
    reason VARCHAR(500),
    changed_by BIGINT REFERENCES users(id),
    changed_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_grade_history_grade ON grade_history (grade_id);
