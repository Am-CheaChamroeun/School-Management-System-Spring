package school_management_system.com.school_management_system.guardian;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GuardianSummary {
    private Long id;
    private String firstName;
    private String lastName;
}
