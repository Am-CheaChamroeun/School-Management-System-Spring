package school_management_system.com.school_management_system.guardian;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class AssignStudentsRequest {

    @NotEmpty(message = "studentIds must not be empty")
    private List<Long> studentIds;
}
