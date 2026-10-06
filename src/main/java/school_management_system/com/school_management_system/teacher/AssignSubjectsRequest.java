package school_management_system.com.school_management_system.teacher;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class AssignSubjectsRequest {

    @NotEmpty(message = "subjectIds must not be empty")
    private List<Long> subjectIds;
}
