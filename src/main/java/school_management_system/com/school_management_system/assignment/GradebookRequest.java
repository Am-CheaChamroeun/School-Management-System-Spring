package school_management_system.com.school_management_system.assignment;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;

import school_management_system.com.school_management_system.grade.ExamType;

public record GradebookRequest(
        @Schema(description = "Assessment category the marks count towards; ASSIGNMENT when left out")
        ExamType examType,
        @Schema(description = "Date the grades are recorded under; the due date when left out")
        LocalDate examDate) {
}
