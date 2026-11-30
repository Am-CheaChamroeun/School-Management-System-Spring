-- Academic years, admissions, student numbers, emergency contacts and lifecycle history.
-- Only adds to existing data; nothing is removed.

CREATE TABLE academic_years (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    closed_at TIMESTAMP,
    closed_by BIGINT REFERENCES users(id),
    CONSTRAINT academic_years_name_uq UNIQUE (name),
    CONSTRAINT academic_years_date_range_check CHECK (end_date > start_date),
    CONSTRAINT academic_years_status_check CHECK (status IN ('PLANNED', 'ACTIVE', 'CLOSED')),
    CONSTRAINT academic_years_no_overlap EXCLUDE USING gist (daterange(start_date, end_date, '[]') WITH &&)
);
CREATE UNIQUE INDEX academic_years_single_active_uq ON academic_years (status) WHERE status = 'ACTIVE';

-- Existing terms stay without a year until an administrator assigns one.
ALTER TABLE terms ADD COLUMN academic_year_id BIGINT REFERENCES academic_years(id);
CREATE INDEX idx_terms_academic_year ON terms (academic_year_id);

-- Student numbers are issued by the database, so no two requests can get the same one.
CREATE SEQUENCE student_number_seq;
CREATE FUNCTION next_student_number() RETURNS VARCHAR AS $$
    SELECT 'STU-' || to_char(CURRENT_DATE, 'YYYY') || '-' || lpad(n::text, greatest(5, length(n::text)), '0')
    FROM (SELECT nextval('student_number_seq') AS n) AS next
$$ LANGUAGE SQL VOLATILE;

ALTER TABLE students
    ADD COLUMN student_number VARCHAR(30),
    ADD COLUMN admission_date DATE;
-- One statement per row in id order, so older students get lower numbers.
DO $$
DECLARE
    student RECORD;
BEGIN
    FOR student IN SELECT id FROM students ORDER BY id LOOP
        UPDATE students SET student_number = next_student_number() WHERE id = student.id;
    END LOOP;
END $$;
ALTER TABLE students
    ALTER COLUMN student_number SET DEFAULT next_student_number(),
    ALTER COLUMN student_number SET NOT NULL,
    ADD CONSTRAINT students_student_number_uq UNIQUE (student_number);

ALTER TABLE students ADD CONSTRAINT students_status_check
    CHECK (status IN ('ACTIVE', 'GRADUATED', 'WITHDRAWN')) NOT VALID;
DO $$
BEGIN
    ALTER TABLE students VALIDATE CONSTRAINT students_status_check;
EXCEPTION WHEN check_violation THEN
    INSERT INTO data_migration_notes (migration, table_name, note)
    VALUES ('V51', 'students', 'Some rows have an unknown status; the rule applies to new and changed rows only.');
END $$;

CREATE TABLE emergency_contacts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    relationship VARCHAR(50) NOT NULL,
    phone_number VARCHAR(30) NOT NULL,
    alternate_phone_number VARCHAR(30),
    priority INTEGER NOT NULL DEFAULT 1 CHECK (priority > 0),
    notes VARCHAR(500)
);
CREATE INDEX idx_emergency_contacts_student ON emergency_contacts (student_id);

CREATE TABLE student_status_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    effective_date DATE NOT NULL,
    reason VARCHAR(500),
    changed_by BIGINT REFERENCES users(id),
    changed_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_student_status_history_student ON student_status_history (student_id);

CREATE TABLE class_room_memberships (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_room_id BIGINT NOT NULL REFERENCES class_rooms(id),
    start_date DATE NOT NULL,
    end_date DATE,
    start_reason VARCHAR(500),
    end_reason VARCHAR(500),
    -- TRUE for rows created by this migration: the real start date is unknown.
    backfilled BOOLEAN NOT NULL DEFAULT FALSE,
    recorded_by BIGINT REFERENCES users(id),
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT class_room_memberships_date_range_check CHECK (end_date IS NULL OR end_date >= start_date)
);
CREATE UNIQUE INDEX class_room_memberships_open_uq ON class_room_memberships (student_id) WHERE end_date IS NULL;
CREATE INDEX idx_class_room_memberships_class_room ON class_room_memberships (class_room_id);
CREATE INDEX idx_class_room_memberships_student ON class_room_memberships (student_id);

INSERT INTO class_room_memberships (student_id, class_room_id, start_date, start_reason, backfilled)
SELECT id, class_room_id, CURRENT_DATE, 'Recorded when history tracking began', TRUE
FROM students WHERE class_room_id IS NOT NULL;

CREATE TABLE homeroom_assignments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    class_room_id BIGINT NOT NULL REFERENCES class_rooms(id) ON DELETE CASCADE,
    teacher_id BIGINT NOT NULL REFERENCES teachers(id),
    start_date DATE NOT NULL,
    end_date DATE,
    backfilled BOOLEAN NOT NULL DEFAULT FALSE,
    recorded_by BIGINT REFERENCES users(id),
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT homeroom_assignments_date_range_check CHECK (end_date IS NULL OR end_date >= start_date)
);
CREATE UNIQUE INDEX homeroom_assignments_open_uq ON homeroom_assignments (class_room_id) WHERE end_date IS NULL;
CREATE INDEX idx_homeroom_assignments_teacher ON homeroom_assignments (teacher_id);

INSERT INTO homeroom_assignments (class_room_id, teacher_id, start_date, backfilled)
SELECT id, teacher_id, CURRENT_DATE, TRUE FROM class_rooms WHERE teacher_id IS NOT NULL;

CREATE TABLE admission_applications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    academic_year_id BIGINT REFERENCES academic_years(id),
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    date_of_birth DATE,
    phone_number VARCHAR(30),
    desired_grade_level INTEGER NOT NULL,
    guardian_name VARCHAR(150) NOT NULL,
    guardian_relationship VARCHAR(50) NOT NULL,
    guardian_phone_number VARCHAR(30) NOT NULL,
    notes VARCHAR(1000),
    status VARCHAR(20) NOT NULL,
    review_note VARCHAR(500),
    reviewed_by BIGINT REFERENCES users(id),
    decided_at TIMESTAMP,
    student_id BIGINT REFERENCES students(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT admission_applications_status_check
        CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'ENROLLED'))
);
-- One application in progress per applicant.
CREATE UNIQUE INDEX admission_applications_open_email_uq ON admission_applications (lower(email))
    WHERE status IN ('SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED');
CREATE INDEX idx_admission_applications_status ON admission_applications (status);
