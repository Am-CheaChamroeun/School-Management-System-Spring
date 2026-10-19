ALTER TABLE timetables
    ADD COLUMN subject_id BIGINT REFERENCES subjects(id),
    ADD COLUMN teacher_id BIGINT REFERENCES teachers(id);
