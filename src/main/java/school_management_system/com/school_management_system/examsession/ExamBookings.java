package school_management_system.com.school_management_system.examsession;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.holiday.HolidayRule;
import school_management_system.com.school_management_system.leave.TeacherDutyRule;
import school_management_system.com.school_management_system.timetable.SlotBooking;
import school_management_system.com.school_management_system.timetable.TimetableChangeRule;

/** Keeps the weekly timetable, holidays and teacher leave clear of booked exams. */
@Component
class ExamBookings implements TimetableChangeRule, HolidayRule, TeacherDutyRule {

    private final ExamSessionRepository examSessionRepository;
    private final Clock clock;

    ExamBookings(ExamSessionRepository examSessionRepository, Clock clock) {
        this.examSessionRepository = examSessionRepository;
        this.clock = clock;
    }

    @Override
    public void assertCanSave(SlotBooking slot) {
        for (ExamSession exam : examSessionRepository
                .findByExamDateGreaterThanEqualOrderByExamDateAscStartTimeAsc(LocalDate.now(clock))) {
            // A class sitting an exam simply misses its own lesson.
            if (exam.getExamDate().getDayOfWeek() != slot.day() || !slot.covers(exam.getExamDate())
                    || exam.getClassRoom().getId().equals(slot.classRoomId())
                    || !exam.overlaps(slot.startTime(), slot.endTime())) {
                continue;
            }
            if (exam.getInvigilator() != null && exam.getInvigilator().getId().equals(slot.teacherId())) {
                throw ApiException.conflict("The teacher invigilates an exam at that time on " + exam.getExamDate());
            }
            if (exam.getRoom().hasName(slot.room())) {
                throw ApiException.conflict("The room holds an exam at that time on " + exam.getExamDate());
            }
        }
    }

    @Override
    public void assertNothingBooked(LocalDate from, LocalDate to) {
        examSessionRepository.acquireLock(JobLocks.SCHEDULE);
        LocalDate start = latest(from, LocalDate.now(clock));
        if (!start.isAfter(to) && examSessionRepository.existsByExamDateBetween(start, to)) {
            throw ApiException.conflict("Exams are booked in those dates; move them first");
        }
    }

    @Override
    public void assertNoDuties(Long teacherId, LocalDate from, LocalDate to) {
        examSessionRepository.acquireLock(JobLocks.SCHEDULE);
        LocalDate start = latest(from, LocalDate.now(clock));
        if (!start.isAfter(to)
                && examSessionRepository.existsByInvigilator_IdAndExamDateBetween(teacherId, start, to)) {
            throw ApiException.conflict("The teacher is due to invigilate in those dates; "
                    + "assign another invigilator first");
        }
    }

    private LocalDate latest(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
