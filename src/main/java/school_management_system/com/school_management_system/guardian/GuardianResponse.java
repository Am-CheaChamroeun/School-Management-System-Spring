package school_management_system.com.school_management_system.guardian;

import java.util.List;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;

@Data
public class GuardianResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private List<StudentSummary> students;
}
