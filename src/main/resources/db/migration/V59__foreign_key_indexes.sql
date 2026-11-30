-- Indexes for foreign keys the application looks up or that are checked when a
-- parent row is deleted. Columns that only record who did something (users are
-- never deleted) are left without one.
--
-- CREATE INDEX blocks writes to the table while it runs; at school scale this
-- takes moments.
CREATE INDEX IF NOT EXISTS idx_timetables_subject ON timetables (subject_id);
CREATE INDEX IF NOT EXISTS idx_invoices_fee_structure ON invoices (fee_structure_id);
CREATE INDEX IF NOT EXISTS idx_payments_reversed_payment ON payments (reversed_payment_id);
CREATE INDEX IF NOT EXISTS idx_fee_structures_term ON fee_structures (term_id);
CREATE INDEX IF NOT EXISTS idx_exam_periods_term ON exam_periods (term_id);
CREATE INDEX IF NOT EXISTS idx_exam_sessions_subject ON exam_sessions (subject_id);
CREATE INDEX IF NOT EXISTS idx_timetable_exceptions_class_room ON timetable_exceptions (class_room_id);
CREATE INDEX IF NOT EXISTS idx_timetable_exceptions_subject ON timetable_exceptions (subject_id);
CREATE INDEX IF NOT EXISTS idx_timetable_exceptions_original_teacher ON timetable_exceptions (original_teacher_id);
CREATE INDEX IF NOT EXISTS idx_homeroom_assignments_class_room ON homeroom_assignments (class_room_id);
CREATE INDEX IF NOT EXISTS idx_admission_applications_academic_year ON admission_applications (academic_year_id);
CREATE INDEX IF NOT EXISTS idx_admission_applications_student ON admission_applications (student_id);
CREATE INDEX IF NOT EXISTS idx_grading_scales_academic_year ON grading_scales (academic_year_id);
CREATE INDEX IF NOT EXISTS idx_assessment_weights_subject ON assessment_weights (subject_id);
CREATE INDEX IF NOT EXISTS idx_attendance_corrections_attendance ON attendance_corrections (attendance_id);
CREATE INDEX IF NOT EXISTS idx_student_scholarships_student ON student_scholarships (student_id);
CREATE INDEX IF NOT EXISTS idx_student_scholarships_scholarship ON student_scholarships (scholarship_id);
CREATE INDEX IF NOT EXISTS idx_rollover_records_from_class_room ON rollover_records (from_class_room_id);
CREATE INDEX IF NOT EXISTS idx_rollover_records_to_class_room ON rollover_records (to_class_room_id);
