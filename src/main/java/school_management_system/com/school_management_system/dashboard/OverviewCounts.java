package school_management_system.com.school_management_system.dashboard;

import java.util.List;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read-only counts, one statement each. */
@Repository
class OverviewCounts {

    private static final String OPEN_ASSIGNMENTS = """
            select count(*) from (
                select distinct a.id, e.student_id
                from assignments a
                join enrollments e on e.subject_id = a.subject_id and e.status = 'ACTIVE'
                left join submissions s on s.assignment_id = a.id and s.student_id = e.student_id
                where e.student_id in (:students) and a.status = 'PUBLISHED' and
            """;

    private final NamedParameterJdbcTemplate jdbc;

    OverviewCounts(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Map<String, Long> forAdministrator(LocalDateTime alertsSince) {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("admissionsToDecide", count(
                "select count(*) from admission_applications where status in ('SUBMITTED', 'UNDER_REVIEW')", Map.of()));
        counts.put("leaveRequests", count("select count(*) from leave_requests where status = 'PENDING'", Map.of()));
        counts.put("absenceExcuses", count("select count(*) from absence_excuses where status = 'PENDING'", Map.of()));
        counts.put("attendanceCorrections", count(
                "select count(*) from attendance_corrections where status = 'PENDING'", Map.of()));
        counts.put("failedEmails", count("select count(*) from email_outbox where status = 'FAILED'", Map.of()));
        counts.put("gradesToApprove", count("select count(*) from grades where status = 'SUBMITTED'", Map.of()));
        counts.put("gradeAppeals", count("select count(*) from grade_appeals where status = 'PENDING'", Map.of()));
        counts.put("attendanceAlerts", count(
                "select count(*) from attendance_alerts where created_at >= :since", Map.of("since", alertsSince)));
        counts.put("openInvoices", count("""
                select count(*) from invoices
                where status <> 'CANCELLED' and amount + adjustment_amount - paid_amount > 0
                """, Map.of()));
        return counts;
    }

    /** Open invoices of one student, with what is still owed on each. */
    List<StudentOverview.NextPayment> openInvoices(Long studentId) {
        return jdbc.query("""
                select id, due_date, amount + adjustment_amount - paid_amount as balance from invoices
                where student_id = :student and status <> 'CANCELLED'
                  and amount + adjustment_amount - paid_amount > 0
                order by due_date, id
                """, Map.of("student", studentId), (row, i) -> new StudentOverview.NextPayment(
                        row.getLong("id"), row.getObject("due_date", LocalDate.class),
                        row.getBigDecimal("balance")));
    }

    /** Lessons held today with at least one enrolled pupil and no attendance taken for any. */
    boolean attendanceMissing(Long classRoomId, Long subjectId, LocalDate date) {
        return jdbc.queryForObject("""
                select count(*) > 0 and count(a.id) = 0
                from enrollments e
                join students s on s.id = e.student_id
                left join terms t on t.id = e.term_id
                left join attendances a on a.enrollment_id = e.id and a.attendance_date = :date
                where s.class_room_id = :classRoom and e.subject_id = :subject and e.status = 'ACTIVE'
                  and (t.id is null or :date between t.start_date and t.end_date)
                """, Map.of("classRoom", classRoomId, "subject", subjectId, "date", date), Boolean.class);
    }

    Map<String, Long> forTeacher(Long teacherId) {
        Map<String, Long> parameters = Map.of("teacher", teacherId);
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("submissionsToReview", count("""
                select count(*) from submissions s join assignments a on a.id = s.assignment_id
                where a.teacher_id = :teacher and s.review_state = 'SUBMITTED'
                """, parameters));
        counts.put("draftAssignments", count(
                "select count(*) from assignments where teacher_id = :teacher and status = 'DRAFT'", parameters));
        return counts;
    }

    /** Work still to hand in, counted once per student and assignment. */
    Map<String, Long> forStudents(Collection<Long> studentIds, LocalDate today) {
        Map<String, Long> counts = new LinkedHashMap<>();
        if (studentIds.isEmpty()) {
            counts.put("assignmentsDue", 0L);
            counts.put("assignmentsReturned", 0L);
            counts.put("assignmentsOverdue", 0L);
            return counts;
        }
        Map<String, Object> parameters = Map.of("students", studentIds, "today", today);
        counts.put("assignmentsDue", count(
                OPEN_ASSIGNMENTS + " s.id is null and a.due_date >= :today) open_work", parameters));
        counts.put("assignmentsReturned", count(
                OPEN_ASSIGNMENTS + " s.review_state = 'RETURNED') open_work", parameters));
        counts.put("assignmentsOverdue", count(
                OPEN_ASSIGNMENTS + " s.id is null and a.due_date < :today) open_work", parameters));
        return counts;
    }

    BigDecimal outstanding(Collection<Long> studentIds) {
        String sql = """
                select coalesce(sum(greatest(amount + adjustment_amount - paid_amount, 0)), 0)
                from invoices where status <> 'CANCELLED'
                """;
        if (studentIds == null) {
            return jdbc.queryForObject(sql, Map.of(), BigDecimal.class);
        }
        return studentIds.isEmpty() ? BigDecimal.ZERO : jdbc.queryForObject(
                sql + " and student_id in (:students)", Map.of("students", studentIds), BigDecimal.class);
    }

    long unread(Long userId) {
        return count("select count(*) from in_app_notifications where recipient_id = :user and not read",
                Map.of("user", userId));
    }

    private long count(String sql, Map<String, ?> parameters) {
        return jdbc.queryForObject(sql, parameters, Long.class);
    }
}
