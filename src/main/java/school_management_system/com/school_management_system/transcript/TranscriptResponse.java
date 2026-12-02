package school_management_system.com.school_management_system.transcript;

import java.math.BigDecimal;
import java.util.List;

public record TranscriptResponse(
        Long studentId,
        String studentNumber,
        String studentName,
        List<TermResult> terms,
        BigDecimal cumulativeGpa,
        int totalCredits) {

    public record TermResult(Long termId, String term, String academicYear, List<SubjectResult> subjects,
            BigDecimal gpa, int credits) {
    }

    /**
     * complete is false while an assessment that carries weight has no published grade.
     * A dropped subject is listed but not counted in any average.
     */
    public record SubjectResult(Long subjectId, String code, String name, int credits, BigDecimal score,
            String letterGrade, BigDecimal gradePoint, boolean complete, boolean dropped) {
    }
}
