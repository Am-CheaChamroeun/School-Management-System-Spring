package school_management_system.com.school_management_system.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TimetableRequest {

    @NotBlank(message = "title is required")
    private String title;

    @NotNull(message = "dayOfWeek is required")
    private DayOfWeek dayOfWeek;

    @NotNull(message = "startTime is required")
    private LocalTime startTime;

    @NotNull(message = "endTime is required")
    private LocalTime endTime;

    private String room;

    private Long classRoomId;
    private Long subjectId;
    private Long teacherId;
}
