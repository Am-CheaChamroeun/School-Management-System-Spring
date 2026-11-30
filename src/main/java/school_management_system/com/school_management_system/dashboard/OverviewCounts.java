package school_management_system.com.school_management_system.dashboard;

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

    Map<String, Long> forAdministrator() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("admissionsToDecide", count(
                "select count(*) from admission_applications where status in ('SUBMITTED', 'UNDER_REVIEW')", Map.of()));
        counts.put("leaveRequests", count("select count(*) from leave_requests where status = 'PENDING'", Map.of()));
        counts.put("absenceExcuses", count("select count(*) from absence_excuses where status = 'PENDING'", Map.of()));
        counts.put("attendanceCorrections", count(
                "select count(*) from attendance_corrections where status = 'PENDING'", Map.of()));
        counts.put("failedEmails", count("select count(*) from email_outbox where status = 'FAILED'", Map.of()));
        return counts;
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
            return counts;
        }
        Map<String, Object> parameters = Map.of("students", studentIds, "today", today);
        counts.put("assignmentsDue", count(
                OPEN_ASSIGNMENTS + " s.id is null and a.due_date >= :today) open_work", parameters));
        counts.put("assignmentsReturned", count(
                OPEN_ASSIGNMENTS + " s.review_state = 'RETURNED') open_work", parameters));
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
