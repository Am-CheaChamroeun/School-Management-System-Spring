package school_management_system.com.school_management_system.teacher;

import java.util.List;

import lombok.Data;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;
import school_management_system.com.school_management_system.timetable.TimetableResponse;

@Data
public class TeacherMeResponse {
    private TeacherResponse profile;
    private List<TimetableResponse> todaysSchedule;
    private List<ClassRoomSummary> classRoomsTaught;
    private long totalStudents;
    private long pendingGradeCount;
}
