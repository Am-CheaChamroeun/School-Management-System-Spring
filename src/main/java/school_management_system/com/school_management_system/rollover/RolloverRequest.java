package school_management_system.com.school_management_system.rollover;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RolloverRequest {

    @Schema(nullable = true, description = "The academic year being finished. May be left out when the "
            + "latest started year ends within a month or has already ended.")
    private Long academicYearId;

    // Every student in fromClassRoom moves to toClassRoom (except the held-back ones).
    @NotNull(message = "mappings is required")
    private List<@Valid ClassRoomMapping> mappings = new ArrayList<>();

    // Every student in these classrooms becomes GRADUATED (except the held-back ones).
    @NotNull(message = "graduatingClassRoomIds is required")
    private List<@NotNull Long> graduatingClassRoomIds = new ArrayList<>();

    // These students stay in their current classroom to repeat the year.
    @NotNull(message = "heldBackStudentIds is required")
    private Set<@NotNull Long> heldBackStudentIds = new HashSet<>();
}
