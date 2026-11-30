package school_management_system.com.school_management_system.report;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ClassRoomAttendanceRate {
    private Long classRoomId;
    private String classRoomName;

    @Schema(description = "Percentage of records marked PRESENT. Late and excused records are not counted as present.")
    private Double attendanceRate;

    private long recordCount;
    private long presentCount;
    private long lateCount;
    private long excusedCount;
    private long absentCount;
}
