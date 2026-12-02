package school_management_system.com.school_management_system.grade;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BulkGradeRequest {

    @NotNull(message = "examType is required")
    private ExamType examType;

    @NotNull(message = "examDate is required")
    private LocalDate examDate;

    @Schema(description = "Keep the grades hidden from students until published")
    private Boolean draft;

    @NotEmpty(message = "entries must not be empty")
    @Valid
    private List<BulkGradeEntry> entries;
}
