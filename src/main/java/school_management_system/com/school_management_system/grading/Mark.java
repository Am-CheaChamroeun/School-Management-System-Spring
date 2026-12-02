package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;

/** A score read against a grading scale. */
public record Mark(String letter, BigDecimal gradePoint) {
}
