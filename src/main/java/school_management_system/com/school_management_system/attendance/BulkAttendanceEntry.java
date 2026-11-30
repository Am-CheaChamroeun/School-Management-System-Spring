package school_management_system.com.school_management_system.attendance;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BulkAttendanceEntry {

    @NotNull(message = "enrollmentId is required")
    private Long enrollmentId;

    @NotNull(message = "status is required")
    private AttendanceStatus status;
}
