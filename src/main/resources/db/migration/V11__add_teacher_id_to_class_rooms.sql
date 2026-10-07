ALTER TABLE class_rooms
    ADD COLUMN teacher_id BIGINT REFERENCES teachers(id);
