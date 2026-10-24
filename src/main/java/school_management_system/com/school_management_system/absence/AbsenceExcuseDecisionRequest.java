package school_management_system.com.school_management_system.absence;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AbsenceExcuseDecisionRequest {

    @Size(max = 500, message = "note must be at most 500 characters")
    private String note;
}
