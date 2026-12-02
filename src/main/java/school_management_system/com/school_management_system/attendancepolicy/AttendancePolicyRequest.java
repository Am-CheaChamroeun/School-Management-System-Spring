package school_management_system.com.school_management_system.attendancepolicy;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AttendancePolicyRequest(
        @NotNull(message = "notifyOnAbsence is required") Boolean notifyOnAbsence,
        @Schema(description = "Absences in a term that raise an alert; omit to switch off") @Min(1) Integer absenceThreshold,
        @Schema(description = "Late arrivals in a term that raise an alert; omit to switch off") @Min(1) Integer lateThreshold,
        @Schema(description = "Days after which teachers must request a correction; omit for no limit")
        @Min(0) Integer teacherEditWindowDays) {
}
