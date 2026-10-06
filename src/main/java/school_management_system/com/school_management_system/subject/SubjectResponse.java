package school_management_system.com.school_management_system.subject;

import java.util.List;

import lombok.Data;

@Data
public class SubjectResponse {
    private Long id;
    private String name;
    private String code;
    private Integer credits;
    private List<TeacherSummary> teachers;
}
