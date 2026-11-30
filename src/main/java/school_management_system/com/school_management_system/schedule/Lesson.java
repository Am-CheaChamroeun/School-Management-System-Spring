package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.timetable.Timetable;

/**
 * One lesson as it is actually held on a date. {@code change} is null for a lesson
 * that follows the weekly timetable.
 */
record Lesson(
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        String title,
        String room,
        ClassRoom classRoom,
        Subject subject,
        Teacher teacher,
        Long timetableId,
        LessonStatus status,
        LessonChange change) {

    static Lesson regular(Timetable slot, LocalDate date) {
        return new Lesson(date, slot.getStartTime(), slot.getEndTime(), slot.getTitle(), slot.getRoom(),
                slot.getClassRoom(), slot.getSubject(), slot.getTeacher(), slot.getId(), LessonStatus.SCHEDULED, null);
    }

    static Lesson changed(LessonChange change) {
        Long timetableId = change.getTimetable() != null ? change.getTimetable().getId() : null;
        return new Lesson(change.getNewDate(), change.getStartTime(), change.getEndTime(), change.getTitle(),
                change.getRoom(), change.getClassRoom(), change.getSubject(), change.getTeacher(), timetableId,
                LessonStatus.valueOf(change.getType().name()), change);
    }

    Lesson replacedByExam() {
        return new Lesson(date, startTime, endTime, title, room, classRoom, subject, teacher, timetableId,
                LessonStatus.REPLACED_BY_EXAM, change);
    }

    boolean held() {
        return status != LessonStatus.CANCELLED && status != LessonStatus.REPLACED_BY_EXAM;
    }

    boolean overlaps(LocalTime start, LocalTime end) {
        return startTime.isBefore(end) && start.isBefore(endTime);
    }
}
