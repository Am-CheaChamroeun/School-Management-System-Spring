package school_management_system.com.school_management_system.gradeappeal;

import java.time.LocalDate;
import java.time.LocalDateTime;

import school_management_system.com.school_management_system.grade.ExamType;

/** The grade fields show the grade as it is now; they are empty while it is back in draft. */
public record GradeAppealResponse(
        Long id,
        Long gradeId,
        Long studentId,
        String subjectName,
        ExamType examType,
        LocalDate examDate,
        Integer currentScore,
        String reason,
        GradeAppealStatus status,
        String decisionNote,
        LocalDateTime decidedAt,
        LocalDateTime createdAt) {
}
