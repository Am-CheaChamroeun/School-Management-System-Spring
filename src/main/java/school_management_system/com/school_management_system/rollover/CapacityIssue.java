package school_management_system.com.school_management_system.rollover;

import lombok.AllArgsConstructor;
import lombok.Data;
import school_management_system.com.school_management_system.student.ClassRoomSummary;

@Data
@AllArgsConstructor
public class CapacityIssue {
    private ClassRoomSummary classRoom;
    private int capacity;
    private int studentCountAfterRollover;
}
