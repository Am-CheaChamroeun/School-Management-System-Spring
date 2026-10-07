package school_management_system.com.school_management_system.classroom;

import lombok.Data;
import school_management_system.com.school_management_system.subject.TeacherSummary;

@Data
public class ClassRoomResponse {
    private Long id;
    private String name;
    private Integer gradeLevel;
    private Integer capacity;
    private TeacherSummary homeroomTeacher;
}
