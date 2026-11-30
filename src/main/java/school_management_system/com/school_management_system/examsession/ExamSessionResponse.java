package school_management_system.com.school_management_system.examsession;

import java.time.LocalDate;
import java.time.LocalTime;

import school_management_system.com.school_management_system.room.RoomResponse;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;

public record ExamSessionResponse(
        Long id,
        Long examPeriodId,
        String examPeriodName,
        SubjectSummary subject,
        ClassRoomSummary classRoom,
        RoomResponse room,
        TeacherSummary invigilator,
        LocalDate examDate,
        LocalTime startTime,
        LocalTime endTime) {
}
