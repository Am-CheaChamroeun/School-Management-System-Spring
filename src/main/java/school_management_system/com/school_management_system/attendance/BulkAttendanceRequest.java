package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BulkAttendanceRequest {

    @NotNull(message = "attendanceDate is required")
    private LocalDate attendanceDate;

    @NotEmpty(message = "entries must not be empty")
    @Valid
    private List<BulkAttendanceEntry> entries;
}
