package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AttendanceRequest {

    @NotNull(message = "enrollmentId is required")
    private Long enrollmentId;

    @NotNull(message = "attendanceDate is required")
    private LocalDate attendanceDate;

    @NotNull(message = "status is required")
    private AttendanceStatus status;
}
