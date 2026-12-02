package school_management_system.com.school_management_system.examsession;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;

public record ExamSessionRequest(
        @NotNull(message = "examPeriodId is required") Long examPeriodId,
        @NotNull(message = "subjectId is required") Long subjectId,
        @NotNull(message = "classRoomId is required") Long classRoomId,
        @NotNull(message = "roomId is required") Long roomId,
        Long invigilatorId,
        @NotNull(message = "examDate is required") LocalDate examDate,
        @NotNull(message = "startTime is required") LocalTime startTime,
        @NotNull(message = "endTime is required") LocalTime endTime) {
}
