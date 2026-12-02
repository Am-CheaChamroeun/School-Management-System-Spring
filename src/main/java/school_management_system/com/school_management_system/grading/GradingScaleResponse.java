package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.List;

public record GradingScaleResponse(Long id, Long academicYearId, String name, List<Band> bands) {

    public record Band(String letter, int minScore, BigDecimal gradePoint) {
    }
}
