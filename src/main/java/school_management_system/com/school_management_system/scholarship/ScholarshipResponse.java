package school_management_system.com.school_management_system.scholarship;

import java.math.BigDecimal;

public record ScholarshipResponse(
        Long id, String name, ScholarshipType type, AwardMode mode, BigDecimal value, boolean active) {

    static ScholarshipResponse from(Scholarship scholarship) {
        return new ScholarshipResponse(scholarship.getId(), scholarship.getName(), scholarship.getType(),
                scholarship.getMode(), scholarship.getValue(), scholarship.isActive());
    }
}
