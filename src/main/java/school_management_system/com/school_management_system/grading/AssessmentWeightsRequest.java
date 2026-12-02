package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import school_management_system.com.school_management_system.grade.ExamType;

public record AssessmentWeightsRequest(
        @Schema(description = "Omit to set the weights for every subject of the term") Long subjectId,
        @NotEmpty(message = "weights must not be empty") List<@Valid Entry> weights) {

    public record Entry(
            @NotNull(message = "examType is required") ExamType examType,
            @NotNull(message = "weight is required") @DecimalMin(value = "0.01") @DecimalMax("100.00")
            @Digits(integer = 3, fraction = 2) BigDecimal weight) {
    }
}
