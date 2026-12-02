package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.List;

import school_management_system.com.school_management_system.grade.ExamType;

public record AssessmentWeightsResponse(Long termId, Long subjectId, List<Entry> weights) {

    public record Entry(ExamType examType, BigDecimal weight) {
    }
}
