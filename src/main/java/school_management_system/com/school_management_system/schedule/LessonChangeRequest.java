package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LessonChangeRequest(
        @NotNull(message = "timetableId is required") Long timetableId,
        @NotNull(message = "lessonDate is required") LocalDate lessonDate,
        @NotNull(message = "type is required") LessonChangeType type,
        @NotBlank(message = "reason is required") @Size(max = 500) String reason,
        @Schema(description = "RESCHEDULED only: the date the lesson moves to") LocalDate newDate,
        @Schema(description = "RESCHEDULED only") LocalTime startTime,
        @Schema(description = "RESCHEDULED only") LocalTime endTime,
        @Schema(description = "RESCHEDULED only; the usual room if omitted") @Size(max = 255) String room,
        @Schema(description = "SUBSTITUTED only") Long substituteTeacherId) {
}
