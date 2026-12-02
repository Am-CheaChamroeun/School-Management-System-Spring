-- Audit H8-H11, M3, L4, L5. Rows that already break a rule are kept, flagged,
-- and listed in data_migration_notes.

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Grades: one grade per enrollment, exam type and date. The newest duplicate wins.
ALTER TABLE grades ADD COLUMN legacy_duplicate BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE grades g SET legacy_duplicate = TRUE WHERE EXISTS (
    SELECT 1 FROM grades n WHERE n.enrollment_id = g.enrollment_id AND n.exam_type = g.exam_type
        AND n.exam_date = g.exam_date AND n.id > g.id);
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V48', 'grades', id, 'Older duplicate grade for the same enrollment, exam type and date.'
FROM grades WHERE legacy_duplicate;
CREATE UNIQUE INDEX grades_enrollment_exam_uq ON grades (enrollment_id, exam_type, exam_date)
    WHERE NOT legacy_duplicate;

-- Check-ins: one open session per person. The newest open session wins.
ALTER TABLE check_ins ADD COLUMN legacy_duplicate BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE check_ins c SET legacy_duplicate = TRUE WHERE c.check_out_time IS NULL AND EXISTS (
    SELECT 1 FROM check_ins n WHERE n.check_out_time IS NULL AND n.id > c.id
        AND (n.student_id = c.student_id OR n.teacher_id = c.teacher_id));
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V48', 'check_ins', id, 'Extra open check-in session; ignored by check-out.'
FROM check_ins WHERE legacy_duplicate;
CREATE UNIQUE INDEX check_ins_open_student_uq ON check_ins (student_id)
    WHERE check_out_time IS NULL AND student_id IS NOT NULL AND NOT legacy_duplicate;
CREATE UNIQUE INDEX check_ins_open_teacher_uq ON check_ins (teacher_id)
    WHERE check_out_time IS NULL AND teacher_id IS NOT NULL AND NOT legacy_duplicate;

-- Terms: at most one current term. The latest-starting current term stays current.
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V48', 'terms', id, 'Was marked current alongside another term; set to not current.'
FROM terms WHERE is_current AND id <> (SELECT id FROM terms WHERE is_current ORDER BY start_date DESC, id DESC LIMIT 1);
UPDATE terms SET is_current = FALSE
WHERE is_current AND id <> (SELECT id FROM terms WHERE is_current ORDER BY start_date DESC, id DESC LIMIT 1);
CREATE UNIQUE INDEX terms_single_current_uq ON terms (is_current) WHERE is_current;

-- Timetables: no teacher, classroom or room double booking.
ALTER TABLE timetables ADD COLUMN conflict_exempt BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE timetables t SET conflict_exempt = TRUE WHERE t.end_time <= t.start_time OR EXISTS (
    SELECT 1 FROM timetables o WHERE o.id < t.id AND o.day_of_week = t.day_of_week
        AND o.start_time < t.end_time AND t.start_time < o.end_time
        AND (o.teacher_id = t.teacher_id OR o.class_room_id = t.class_room_id
             OR (NULLIF(btrim(o.room), '') IS NOT NULL AND lower(btrim(o.room)) = lower(btrim(t.room)))));
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V48', 'timetables', id, 'Overlaps an earlier slot or has an invalid time range; fix or delete it.'
FROM timetables WHERE conflict_exempt;

ALTER TABLE timetables ADD CONSTRAINT timetables_teacher_no_overlap EXCLUDE USING gist (
    teacher_id WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&
) WHERE (NOT conflict_exempt AND teacher_id IS NOT NULL);
ALTER TABLE timetables ADD CONSTRAINT timetables_class_room_no_overlap EXCLUDE USING gist (
    class_room_id WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&
) WHERE (NOT conflict_exempt AND class_room_id IS NOT NULL);
ALTER TABLE timetables ADD CONSTRAINT timetables_room_no_overlap EXCLUDE USING gist (
    (lower(btrim(room))) WITH =, day_of_week WITH =,
    int4range(EXTRACT(EPOCH FROM start_time)::int, EXTRACT(EPOCH FROM end_time)::int) WITH &&
) WHERE (NOT conflict_exempt AND room IS NOT NULL AND btrim(room) <> '');

-- CHECK constraints. Added NOT VALID (enforced for every new or changed row),
-- then validated; if old rows break a rule the constraint stays NOT VALID.
DO $$
DECLARE
    rule RECORD;
BEGIN
    FOR rule IN SELECT * FROM (VALUES
        ('grades', 'grades_score_check', 'score BETWEEN 0 AND 100'),
        ('invoices', 'invoices_amount_check', 'amount > 0'),
        ('invoices', 'invoices_status_check', 'status IN (''UNPAID'',''PARTIALLY_PAID'',''PAID'',''OVERDUE'',''CANCELLED'')'),
        ('payments', 'payments_sign_check', '(kind = ''PAYMENT'' AND amount > 0) OR (kind = ''REVERSAL'' AND amount < 0)'),
        ('fee_structures', 'fee_structures_amount_check', 'amount > 0'),
        ('terms', 'terms_date_range_check', 'end_date > start_date'),
        ('holidays', 'holidays_date_range_check', 'end_date >= start_date'),
        ('exam_periods', 'exam_periods_date_range_check', 'end_date >= start_date'),
        ('leave_requests', 'leave_requests_date_range_check', 'end_date >= start_date'),
        ('absence_excuses', 'absence_excuses_date_range_check', 'end_date >= start_date'),
        ('timetables', 'timetables_time_range_check', 'end_time > start_time'),
        ('class_rooms', 'class_rooms_capacity_check', 'capacity IS NULL OR capacity > 0'),
        ('subjects', 'subjects_credits_check', 'credits IS NULL OR credits >= 0'),
        ('enrollments', 'enrollments_status_check', 'status IN (''ACTIVE'',''COMPLETED'',''DROPPED'')'),
        ('attendances', 'attendances_status_check', 'status IN (''PRESENT'',''ABSENT'',''LATE'',''EXCUSED'')'),
        ('users', 'users_role_check', 'role IN (''ADMIN'',''TEACHER'',''STUDENT'',''PARENT'')')
    ) AS r(tbl, name, expr)
    LOOP
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I CHECK (%s) NOT VALID', rule.tbl, rule.name, rule.expr);
        BEGIN
            EXECUTE format('ALTER TABLE %I VALIDATE CONSTRAINT %I', rule.tbl, rule.name);
        EXCEPTION WHEN check_violation THEN
            INSERT INTO data_migration_notes (migration, table_name, note)
            VALUES ('V48', rule.tbl, 'Existing rows break ' || rule.name || '; it applies to new and changed rows only.');
        END;
    END LOOP;
END $$;

-- Indexes for foreign keys and common filters.
CREATE INDEX idx_invoices_student ON invoices (student_id);
CREATE INDEX idx_invoices_status_due ON invoices (status, due_date);
CREATE INDEX idx_payments_invoice ON payments (invoice_id);
CREATE INDEX idx_enrollments_term ON enrollments (term_id);
CREATE INDEX idx_enrollments_subject ON enrollments (subject_id);
CREATE INDEX idx_grades_enrollment ON grades (enrollment_id);
CREATE INDEX idx_attendances_date ON attendances (attendance_date);
CREATE INDEX idx_notifications_recipient ON in_app_notifications (recipient_id, created_at DESC);
CREATE INDEX idx_submissions_student ON submissions (student_id);
CREATE INDEX idx_assignments_subject ON assignments (subject_id);
CREATE INDEX idx_assignments_teacher ON assignments (teacher_id);
CREATE INDEX idx_students_class_room ON students (class_room_id);
CREATE INDEX idx_class_rooms_teacher ON class_rooms (teacher_id);
CREATE INDEX idx_timetables_teacher_day ON timetables (teacher_id, day_of_week);
CREATE INDEX idx_timetables_class_room_day ON timetables (class_room_id, day_of_week);
CREATE INDEX idx_guardian_students_student ON guardian_students (student_id);
CREATE INDEX idx_teacher_subjects_subject ON teacher_subjects (subject_id);
CREATE INDEX idx_leave_requests_student ON leave_requests (student_id);
CREATE INDEX idx_leave_requests_teacher ON leave_requests (teacher_id);
CREATE INDEX idx_absence_excuses_student ON absence_excuses (student_id);
CREATE INDEX idx_absence_excuses_guardian ON absence_excuses (guardian_id);
CREATE INDEX idx_conversations_guardian ON conversations (guardian_id);
CREATE INDEX idx_conversations_teacher ON conversations (teacher_id);
CREATE INDEX idx_conversations_student ON conversations (student_id);
CREATE INDEX idx_check_ins_student ON check_ins (student_id);
CREATE INDEX idx_check_ins_teacher ON check_ins (teacher_id);
CREATE INDEX idx_announcements_class_room ON announcements (class_room_id);
