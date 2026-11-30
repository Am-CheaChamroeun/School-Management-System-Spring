package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;

public record LessonResponse(
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        String title,
        String room,
        ClassRoomSummary classRoom,
        SubjectSummary subject,
        TeacherSummary teacher,
        LessonStatus status,
        Long timetableId,
        Long changeId,
        LocalDate originalDate,
        TeacherSummary originalTeacher,
        String reason) {
}
