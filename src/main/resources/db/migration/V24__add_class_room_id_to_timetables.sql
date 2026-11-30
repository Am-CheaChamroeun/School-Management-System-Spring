ALTER TABLE timetables
    ADD COLUMN class_room_id BIGINT REFERENCES class_rooms(id);
