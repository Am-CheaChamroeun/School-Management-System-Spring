package school_management_system.com.school_management_system.schedule;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.examsession.ExamClashRule;
import school_management_system.com.school_management_system.examsession.ExamSession;
import school_management_system.com.school_management_system.holiday.HolidayRule;
import school_management_system.com.school_management_system.leave.TeacherDutyRule;
import school_management_system.com.school_management_system.timetable.SlotBooking;
import school_management_system.com.school_management_system.timetable.TimetableChangeRule;

/** Keeps the weekly timetable, exams, holidays and teacher leave consistent with dated lessons. */
@Component
class LessonBookings implements TimetableChangeRule, ExamClashRule, HolidayRule, TeacherDutyRule {

    private final LessonCalendar calendar;
    private final LessonChangeRepository changeRepository;
    private final Clock clock;

    LessonBookings(LessonCalendar calendar, LessonChangeRepository changeRepository, Clock clock) {
        this.calendar = calendar;
        this.changeRepository = changeRepository;
        this.clock = clock;
    }

    @Override
    public void assertCanSave(SlotBooking slot) {
        for (LessonChange change : changeRepository.findHeldFrom(LocalDate.now(clock))) {
            boolean sameSlot = change.getTimetable() != null && change.getTimetable().getId().equals(slot.slotId());
            if (sameSlot || change.getNewDate().getDayOfWeek() != slot.day() || !slot.covers(change.getNewDate())
                    || !Lesson.changed(change).overlaps(slot.startTime(), slot.endTime())) {
                continue;
            }
            boolean teacher = change.getTeacher() != null && change.getTeacher().getId().equals(slot.teacherId());
            boolean classRoom = change.getClassRoom() != null
                    && change.getClassRoom().getId().equals(slot.classRoomId());
            boolean room = slot.room() != null && change.getRoom() != null
                    && slot.room().trim().equalsIgnoreCase(change.getRoom().trim());
            if (teacher || classRoom || room) {
                throw ApiException.conflict("The " + (teacher ? "teacher" : classRoom ? "class" : "room")
                        + " has a changed lesson at that time on " + change.getNewDate());
            }
        }
    }

    @Override
    public void assertCanMove(Long slotId) {
        if (changeRepository.existsUpcomingForSlot(slotId, LocalDate.now(clock))) {
            throw ApiException.conflict("This lesson has upcoming changes; delete them before moving or "
                    + "deleting it");
        }
    }

    @Override
    public void assertCanEnd(Long slotId, LocalDate lastDate) {
        if (changeRepository.existsUpcomingForSlot(slotId, lastDate.plusDays(1))) {
            throw ApiException.conflict("This lesson has changes after " + lastDate + "; delete them first");
        }
    }

    @Override
    public void assertFree(ExamSession exam) {
        for (Lesson lesson : calendar.between(exam.getExamDate(), exam.getExamDate())) {
            if (!lesson.held() || !lesson.overlaps(exam.getStartTime(), exam.getEndTime())) {
                continue;
            }
            // The calendar does not yet know this sitting; the class's own usual lesson gives way to it.
            if (lesson.classRoom() != null && lesson.classRoom().getId().equals(exam.getClassRoom().getId())) {
                if (lesson.status() == LessonStatus.RESCHEDULED) {
                    throw ApiException.conflict("A lesson was moved to that time for this class");
                }
                continue;
            }
            if (exam.getInvigilator() != null && lesson.teacher() != null
                    && lesson.teacher().getId().equals(exam.getInvigilator().getId())) {
                throw ApiException.conflict("The invigilator teaches a lesson at that time");
            }
            if (exam.getRoom().hasName(lesson.room())) {
                throw ApiException.conflict("A lesson is using the room at that time");
            }
        }
    }

    @Override
    public void assertNothingBooked(LocalDate from, LocalDate to) {
        changeRepository.acquireLock(JobLocks.SCHEDULE);
        boolean booked = changeRepository.findHeldFrom(LocalDate.now(clock)).stream()
                .anyMatch(change -> !change.getNewDate().isBefore(from) && !change.getNewDate().isAfter(to));
        if (booked) {
            throw ApiException.conflict("Lessons were moved or given to a substitute in those dates; "
                    + "delete those changes first");
        }
    }

    @Override
    public void assertNoDuties(Long teacherId, LocalDate from, LocalDate to) {
        changeRepository.acquireLock(JobLocks.SCHEDULE);
        boolean covering = changeRepository.findHeldFrom(LocalDate.now(clock)).stream()
                .anyMatch(change -> change.getType() == LessonChangeType.SUBSTITUTED
                        && change.getTeacher() != null && change.getTeacher().getId().equals(teacherId)
                        && !change.getNewDate().isBefore(from) && !change.getNewDate().isAfter(to));
        if (covering) {
            throw ApiException.conflict("The teacher is covering lessons in those dates; "
                    + "assign another substitute first");
        }
    }
}
