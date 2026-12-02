package school_management_system.com.school_management_system.attendancecorrection;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import school_management_system.com.school_management_system.attendance.AttendanceStatus;

public record CorrectionRequest(
        @NotNull(message = "attendanceId is required") Long attendanceId,
        @Schema(description = "PRESENT, ABSENT or LATE; use an absence excuse to excuse an absence")
        @NotNull(message = "requestedStatus is required") AttendanceStatus requestedStatus,
        @NotBlank(message = "reason is required") @Size(max = 500) String reason) {
}
