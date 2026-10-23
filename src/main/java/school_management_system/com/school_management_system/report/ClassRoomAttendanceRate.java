package school_management_system.com.school_management_system.report;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ClassRoomAttendanceRate {
    private Long classRoomId;
    private String classRoomName;
    private Double attendanceRate;
}
