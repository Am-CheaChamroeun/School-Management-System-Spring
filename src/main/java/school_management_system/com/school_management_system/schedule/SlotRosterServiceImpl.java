package school_management_system.com.school_management_system.schedule;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableNotFoundException;
import school_management_system.com.school_management_system.timetable.TimetableRepository;

@Service
public class SlotRosterServiceImpl implements SlotRosterService {

    private final TimetableRepository timetableRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public SlotRosterServiceImpl(
            TimetableRepository timetableRepository,
            EnrollmentRepository enrollmentRepository,
            AttendanceRepository attendanceRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.timetableRepository = timetableRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.attendanceRepository = attendanceRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SlotRosterEntry> getRoster(Long timetableId, LocalDate date) {
        Timetable slot = timetableRepository.findById(timetableId)
                .orElseThrow(() -> new TimetableNotFoundException(timetableId));
        LocalDate today = LocalDate.now(clock);
        // Only the teacher who holds the slot now; one who has been replaced loses the list.
        if (currentUserProvider.isTeacher()
                && (slot.getTeacher() == null
                        || !slot.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId())
                        || !slot.isInForceOn(today))) {
            throw new AccessDeniedException("Only the teacher of this lesson can see its list");
        }
        LocalDate day = date != null ? date : today;
        if (slot.getDayOfWeek() != day.getDayOfWeek() || !slot.isInForceOn(day)) {
            throw ApiException.badRequest("This lesson is not timetabled on " + day);
        }
        if (slot.getClassRoom() == null || slot.getSubject() == null) {
            return List.of();
        }

        List<Enrollment> enrollments = enrollmentRepository
                .findByStudent_ClassRoom_IdAndSubject_IdAndStatusOrderByIdAsc(
                        slot.getClassRoom().getId(), slot.getSubject().getId(), EnrollmentStatus.ACTIVE)
                .stream()
                .filter(enrollment -> enrollment.getTerm() == null
                        || !day.isBefore(enrollment.getTerm().getStartDate())
                                && !day.isAfter(enrollment.getTerm().getEndDate()))
                .toList();
        Map<Long, Attendance> taken = enrollments.isEmpty() ? Map.of() : attendanceRepository
                .findByEnrollment_IdInAndAttendanceDate(enrollments.stream().map(Enrollment::getId).toList(), day)
                .stream()
                .collect(Collectors.toMap(a -> a.getEnrollment().getId(), Function.identity(), (a, b) -> b));

        return enrollments.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getStudent().getLastName(),
                                String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(e -> e.getStudent().getFirstName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Enrollment::getId))
                .map(enrollment -> entry(enrollment, taken.get(enrollment.getId())))
                .toList();
    }

    private SlotRosterEntry entry(Enrollment enrollment, Attendance attendance) {
        var student = enrollment.getStudent();
        return new SlotRosterEntry(enrollment.getId(), student.getStudentNumber(),
                new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()),
                attendance == null ? null : attendance.getId(),
                attendance == null ? null : attendance.getStatus());
    }
}
