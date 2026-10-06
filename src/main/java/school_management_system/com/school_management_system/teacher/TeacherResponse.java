package school_management_system.com.school_management_system.teacher;

import java.util.List;

import lombok.Data;

@Data
public class TeacherResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    private List<SubjectSummary> subjects;
}
