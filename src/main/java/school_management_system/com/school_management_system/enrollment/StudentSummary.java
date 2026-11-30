package school_management_system.com.school_management_system.enrollment;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class StudentSummary {
    private Long id;
    private String firstName;
    private String lastName;
}
