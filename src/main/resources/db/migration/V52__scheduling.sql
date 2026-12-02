-- One-off changes to lessons, exam rooms and exam sessions. New tables only.

-- Keeps a copy of the lesson as it was, so history survives edits to the weekly timetable.
CREATE TABLE timetable_exceptions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timetable_id BIGINT REFERENCES timetables(id) ON DELETE SET NULL,
    lesson_date DATE NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(255),
    class_room_id BIGINT REFERENCES class_rooms(id),
    subject_id BIGINT REFERENCES subjects(id),
    original_teacher_id BIGINT REFERENCES teachers(id),
    original_start_time TIME NOT NULL,
    original_end_time TIME NOT NULL,
    new_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    room VARCHAR(255),
    teacher_id BIGINT REFERENCES teachers(id),
    reason VARCHAR(500) NOT NULL,
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT timetable_exceptions_lesson_uq UNIQUE (timetable_id, lesson_date),
    CONSTRAINT timetable_exceptions_type_check CHECK (type IN ('CANCELLED', 'RESCHEDULED', 'SUBSTITUTED')),
    CONSTRAINT timetable_exceptions_time_range_check CHECK (end_time > start_time)
);
CREATE INDEX idx_timetable_exceptions_lesson_date ON timetable_exceptions (lesson_date);
CREATE INDEX idx_timetable_exceptions_new_date ON timetable_exceptions (new_date);
CREATE INDEX idx_timetable_exceptions_teacher ON timetable_exceptions (teacher_id, new_date);

CREATE TABLE rooms (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0)
);
CREATE UNIQUE INDEX rooms_name_uq ON rooms (lower(trim(name)));

CREATE TABLE exam_sessions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    exam_period_id BIGINT NOT NULL REFERENCES exam_periods(id),
    subject_id BIGINT NOT NULL REFERENCES subjects(id),
    class_room_id BIGINT NOT NULL REFERENCES class_rooms(id),
    room_id BIGINT NOT NULL REFERENCES rooms(id),
    invigilator_id BIGINT REFERENCES teachers(id),
    exam_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    CONSTRAINT exam_sessions_subject_class_uq UNIQUE (exam_period_id, subject_id, class_room_id),
    CONSTRAINT exam_sessions_time_range_check CHECK (end_time > start_time),
    CONSTRAINT exam_sessions_class_room_no_overlap EXCLUDE USING gist (
        class_room_id WITH =, tsrange(exam_date + start_time, exam_date + end_time) WITH &&),
    CONSTRAINT exam_sessions_room_no_overlap EXCLUDE USING gist (
        room_id WITH =, tsrange(exam_date + start_time, exam_date + end_time) WITH &&),
    CONSTRAINT exam_sessions_invigilator_no_overlap EXCLUDE USING gist (
        invigilator_id WITH =, tsrange(exam_date + start_time, exam_date + end_time) WITH &&)
);
CREATE INDEX idx_exam_sessions_date ON exam_sessions (exam_date);
