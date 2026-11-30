package school_management_system.com.school_management_system.rollover;

import lombok.AllArgsConstructor;
import lombok.Data;
import school_management_system.com.school_management_system.student.ClassRoomSummary;

@Data
@AllArgsConstructor
public class ClassRoomMoveSummary {
    private ClassRoomSummary from;
    private ClassRoomSummary to;
    private int studentCount;
}
