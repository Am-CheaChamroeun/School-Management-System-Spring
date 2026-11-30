package school_management_system.com.school_management_system.grade;

import java.time.LocalDate;

/**
 * Carries plain data, not the Grade/Enrollment entities - the listener runs
 * async, on a separate thread, potentially after this request's Hibernate
 * session has already closed, so touching a lazy entity field there would
 * risk a LazyInitializationException. Resolving everything up front, while
 * still inside the original request, avoids that entirely.
 */
public record GradePostedEvent(
        Long studentId,
        String studentEmail,
        String studentFirstName,
        Long studentUserId,
        String subjectName,
        ExamType examType,
        int score,
        String letterGrade,
        LocalDate examDate,
        boolean updated) {

    /** A newly posted grade. */
    public GradePostedEvent(Long studentId, String studentEmail, String studentFirstName, Long studentUserId,
            String subjectName, ExamType examType, int score, String letterGrade, LocalDate examDate) {
        this(studentId, studentEmail, studentFirstName, studentUserId, subjectName, examType, score, letterGrade,
                examDate, false);
    }
}
