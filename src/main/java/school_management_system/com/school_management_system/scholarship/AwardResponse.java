package school_management_system.com.school_management_system.scholarship;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AwardResponse(
        Long id,
        Long studentId,
        ScholarshipResponse scholarship,
        LocalDate validFrom,
        LocalDate validTo,
        LocalDateTime assignedAt,
        LocalDateTime revokedAt,
        String revokeReason) {

    static AwardResponse from(StudentScholarship award) {
        return new AwardResponse(award.getId(), award.getStudent().getId(),
                ScholarshipResponse.from(award.getScholarship()), award.getValidFrom(), award.getValidTo(),
                award.getAssignedAt(), award.getRevokedAt(), award.getRevokeReason());
    }
}
