package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TimetableRequest {

    @NotBlank(message = "title is required")
    @Size(max = 255, message = "title must be at most 255 characters")
    private String title;

    @NotNull(message = "dayOfWeek is required")
    private DayOfWeek dayOfWeek;

    @NotNull(message = "startTime is required")
    private LocalTime startTime;

    @NotNull(message = "endTime is required")
    private LocalTime endTime;

    @Size(max = 100, message = "room must be at most 100 characters")
    private String room;

    @Schema(nullable = true, description = "Optional: leave empty for a slot that belongs to no class, such as a staff meeting.")
    private Long classRoomId;

    @Schema(nullable = true, description = "Optional: leave empty for a non-teaching slot, such as a break or an assembly.")
    private Long subjectId;

    @Schema(nullable = true, description = "Optional. A teacher only sees a class through a slot or as its homeroom teacher.")
    private Long teacherId;

    @Schema(nullable = true, description = "First date the slot is in force. On an update, leave empty to keep it.")
    private LocalDate validFrom;
    @Schema(nullable = true, description = "Last date the slot is in force. On an update, leave empty to keep it.")
    private LocalDate validTo;
}
