package school_management_system.com.school_management_system.rollover;

import lombok.AllArgsConstructor;
import lombok.Data;
import school_management_system.com.school_management_system.student.ClassRoomSummary;

@Data
@AllArgsConstructor
public class ClassRoomGraduationSummary {
    private ClassRoomSummary classRoom;
    private int studentCount;
}
