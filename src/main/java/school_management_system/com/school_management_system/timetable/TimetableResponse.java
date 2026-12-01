package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;

import lombok.Data;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Data
public class TimetableResponse {
    private Long id;
    private String title;
    private DayOfWeek dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private String room;
    private ClassRoomSummary classRoom;
    private SubjectSummary subject;
    private TeacherSummary teacher;
    private LocalDate validFrom;
    private LocalDate validTo;
}
