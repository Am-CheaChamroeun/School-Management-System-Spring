-- A weekly slot can now start and end on a date, so that replacing it keeps the
-- earlier arrangement on record. Existing slots have no dates: always in force.
ALTER TABLE timetables ADD COLUMN valid_from DATE;
ALTER TABLE timetables ADD COLUMN valid_to DATE;
ALTER TABLE timetables ADD CONSTRAINT timetables_valid_period_check
    CHECK (valid_from IS NULL OR valid_to IS NULL OR valid_to >= valid_from);

-- Two slots now clash only if their dates overlap too. A missing date is unbounded.
ALTER TABLE timetables DROP CONSTRAINT timetables_teacher_no_overlap;
ALTER TABLE timetables DROP CONSTRAINT timetables_class_room_no_overlap;
ALTER TABLE timetables DROP CONSTRAINT timetables_room_no_overlap;

ALTER TABLE timetables ADD CONSTRAINT timetables_teacher_no_overlap EXCLUDE USING gist (
    teacher_id WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&,
    daterange(valid_from, valid_to, '[]') WITH &&
) WHERE (NOT conflict_exempt AND teacher_id IS NOT NULL);
ALTER TABLE timetables ADD CONSTRAINT timetables_class_room_no_overlap EXCLUDE USING gist (
    class_room_id WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&,
    daterange(valid_from, valid_to, '[]') WITH &&
) WHERE (NOT conflict_exempt AND class_room_id IS NOT NULL);
ALTER TABLE timetables ADD CONSTRAINT timetables_room_no_overlap EXCLUDE USING gist (
    (lower(btrim(room))) WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&,
    daterange(valid_from, valid_to, '[]') WITH &&
) WHERE (NOT conflict_exempt AND room IS NOT NULL AND btrim(room) <> '');
