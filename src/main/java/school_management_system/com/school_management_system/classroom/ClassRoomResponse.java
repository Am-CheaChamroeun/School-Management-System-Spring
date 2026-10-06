package school_management_system.com.school_management_system.classroom;

import lombok.Data;

@Data
public class ClassRoomResponse {
    private Long id;
    private String name;
    private Integer gradeLevel;
    private Integer capacity;
}
