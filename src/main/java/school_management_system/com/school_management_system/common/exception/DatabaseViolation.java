package school_management_system.com.school_management_system.common.exception;

import java.sql.SQLException;
import java.util.Map;

import org.springframework.http.HttpStatus;

/** Translates a PostgreSQL constraint failure into a safe, useful API error. */
record DatabaseViolation(HttpStatus status, String message, String constraint, String sqlState) {

    private static final Map<String, String> KNOWN = Map.ofEntries(
            Map.entry("students_email_key", "A student with this email already exists"),
            Map.entry("teachers_email_key", "A teacher with this email already exists"),
            Map.entry("guardians_email_key", "A guardian with this email already exists"),
            Map.entry("users_email_key", "An account with this email already exists"),
            Map.entry("subjects_code_key", "A subject with this code already exists"),
            Map.entry("attendances_enrollment_id_attendance_date_key",
                    "Attendance is already recorded for this enrollment and date"),
            Map.entry("enrollments_student_subject_term_key", "The student is already enrolled in this subject this term"),
            Map.entry("submissions_assignment_id_student_id_key", "This assignment has already been submitted"),
            Map.entry("grades_enrollment_exam_uq",
                    "A grade for this enrollment, exam type and date already exists; update it instead"),
            Map.entry("payments_idempotency_key_uq", "This idempotency key has already been used"),
            Map.entry("invoice_adjustments_idempotency_key_uq", "This idempotency key has already been used"),
            Map.entry("invoices_student_fee_structure_uq", "The student already has an invoice for this fee structure"),
            Map.entry("invoices_paid_within_net_check", "Payments cannot exceed the invoice balance"),
            Map.entry("check_ins_open_student_uq", "You are already checked in"),
            Map.entry("check_ins_open_teacher_uq", "You are already checked in"),
            Map.entry("terms_single_current_uq", "Another term was activated at the same time. Please retry."),
            Map.entry("timetables_teacher_no_overlap", "The teacher already has a class at that time"),
            Map.entry("timetables_class_room_no_overlap", "The classroom already has a class at that time"),
            Map.entry("timetables_room_no_overlap", "The room is already booked at that time"),
            Map.entry("rollover_records_student_cycle_uq", "A student was already rolled over in this cycle"),
            Map.entry("academic_years_name_uq", "An academic year with this name already exists"),
            Map.entry("academic_years_no_overlap", "Academic years cannot overlap"),
            Map.entry("academic_years_single_active_uq", "Another year was activated at the same time. Please retry."),
            Map.entry("admission_applications_open_email_uq", "An application for this email is already in progress"),
            Map.entry("class_room_memberships_open_uq", "The student was moved at the same time. Please retry."),
            Map.entry("homeroom_assignments_open_uq", "The classroom was changed at the same time. Please retry."),
            Map.entry("timetable_exceptions_lesson_uq", "This lesson already has a change; delete it first"),
            Map.entry("grading_scales_year_uq", "The scale was changed at the same time. Please retry."),
            Map.entry("assessment_weights_uq", "The weights were changed at the same time. Please retry."),
            Map.entry("attendance_corrections_pending_uq", "A correction for this record is already waiting"),
            Map.entry("scholarships_name_uq", "A scholarship with this name already exists"),
            Map.entry("student_scholarships_open_uq", "The student already has this award"),
            Map.entry("installments_open_uq", "The plan was changed at the same time. Please retry."),
            Map.entry("rooms_name_uq", "A room with this name already exists"),
            Map.entry("exam_sessions_subject_class_uq",
                    "This class already sits this subject in the exam period"),
            Map.entry("exam_sessions_class_room_no_overlap", "The class already has an exam at that time"),
            Map.entry("exam_sessions_room_no_overlap", "The room is already booked for an exam at that time"),
            Map.entry("exam_sessions_invigilator_no_overlap", "The invigilator is already supervising at that time"));

    static DatabaseViolation from(Throwable ex) {
        String state = null;
        String constraint = null;
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException hibernate
                    && hibernate.getConstraintName() != null) {
                constraint = hibernate.getConstraintName();
            }
            if (cause instanceof SQLException sql) {
                state = sql.getSQLState();
                if (constraint == null) {
                    constraint = constraintNameIn(sql.getMessage());
                }
            }
        }
        if (constraint != null && KNOWN.containsKey(constraint)) {
            return new DatabaseViolation(HttpStatus.CONFLICT, KNOWN.get(constraint), constraint, state);
        }
        return switch (state == null ? "" : state) {
            case "23505", "23P01" -> new DatabaseViolation(HttpStatus.CONFLICT,
                    "The change conflicts with an existing record", constraint, state);
            case "23503" -> new DatabaseViolation(HttpStatus.CONFLICT,
                    "The record is referenced by other records, or refers to one that does not exist", constraint, state);
            case "22001" -> new DatabaseViolation(HttpStatus.BAD_REQUEST, "A text value is too long", constraint, state);
            case "22003" -> new DatabaseViolation(HttpStatus.BAD_REQUEST, "A number is out of range", constraint, state);
            case "23502", "23514" -> new DatabaseViolation(HttpStatus.BAD_REQUEST,
                    "A value is missing or not allowed", constraint, state);
            default -> new DatabaseViolation(HttpStatus.CONFLICT, "The change could not be saved", constraint, state);
        };
    }

    private static String constraintNameIn(String message) {
        if (message == null) {
            return null;
        }
        return KNOWN.keySet().stream().filter(message::contains).findFirst().orElse(null);
    }
}
