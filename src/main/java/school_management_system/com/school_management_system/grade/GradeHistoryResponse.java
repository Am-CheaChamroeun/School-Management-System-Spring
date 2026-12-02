package school_management_system.com.school_management_system.grade;

import java.time.LocalDateTime;

public record GradeHistoryResponse(
        GradeAction action,
        Integer oldScore,
        Integer newScore,
        GradeStatus oldStatus,
        GradeStatus newStatus,
        String reason,
        Long changedByUserId,
        LocalDateTime changedAt) {
}
