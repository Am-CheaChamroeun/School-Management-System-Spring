package school_management_system.com.school_management_system.report;

import java.time.LocalDate;
import java.util.List;

import lombok.Data;

@Data
public class AttendanceSummaryResponse {
    private LocalDate from;
    private LocalDate to;
    private List<ClassRoomAttendanceRate> classRooms;
}
