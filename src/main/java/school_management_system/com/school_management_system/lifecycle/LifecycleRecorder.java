package school_management_system.com.school_management_system.lifecycle;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.teacher.Teacher;

/**
 * Writes the history of students and classes. Every place that moves a student,
 * changes a status or changes a homeroom teacher reports it here, in the same
 * transaction as the change.
 */
@Component
public class LifecycleRecorder {

    private final StudentStatusChangeRepository statusRepository;
    private final ClassRoomMembershipRepository membershipRepository;
    private final HomeroomAssignmentRepository homeroomRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public LifecycleRecorder(
            StudentStatusChangeRepository statusRepository,
            ClassRoomMembershipRepository membershipRepository,
            HomeroomAssignmentRepository homeroomRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.statusRepository = statusRepository;
        this.membershipRepository = membershipRepository;
        this.homeroomRepository = homeroomRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /** An omitted effective date means today. */
    public LocalDate effectiveOn(LocalDate requested) {
        return requested != null ? requested : today();
    }

    public void statusChanged(Student student, StudentStatus from, LocalDate effectiveDate, String reason) {
        StudentStatusChange change = new StudentStatusChange();
        change.setStudent(student);
        change.setFromStatus(from);
        change.setToStatus(student.getStatus());
        change.setEffectiveDate(effectiveDate != null ? effectiveDate : today());
        change.setReason(reason);
        change.setChangedBy(currentUserProvider.getUserIdOrNull());
        change.setChangedAt(LocalDateTime.now(clock));
        statusRepository.save(change);
    }

    /** Closes the student's open membership and opens one for the new class, if there is one. */
    public void movedTo(Student student, ClassRoom target, LocalDate effectiveDate, String reason) {
        LocalDate date = effectiveDate != null ? effectiveDate : today();
        Optional<ClassRoomMembership> open = membershipRepository.findByStudent_IdAndEndDateIsNull(student.getId());
        if (open.isPresent()) {
            ClassRoomMembership current = open.get();
            if (target != null && current.getClassRoom().getId().equals(target.getId())) {
                return;
            }
            if (date.isBefore(current.getStartDate())) {
                throw ApiException.badRequest("The effective date is before the student joined the current class ("
                        + current.getStartDate() + ")");
            }
            current.setEndDate(date);
            current.setEndReason(reason);
            // Written before the new row, so a student never has two open memberships.
            membershipRepository.saveAndFlush(current);
        }
        if (target != null) {
            ClassRoomMembership next = new ClassRoomMembership();
            next.setStudent(student);
            next.setClassRoom(target);
            next.setStartDate(date);
            next.setStartReason(reason);
            next.setRecordedBy(currentUserProvider.getUserIdOrNull());
            next.setRecordedAt(LocalDateTime.now(clock));
            membershipRepository.save(next);
        }
    }

    public void homeroomChanged(ClassRoom classRoom, Teacher teacher) {
        Optional<HomeroomAssignment> open = homeroomRepository.findByClassRoom_IdAndEndDateIsNull(classRoom.getId());
        if (open.isPresent()) {
            HomeroomAssignment current = open.get();
            if (teacher != null && current.getTeacher().getId().equals(teacher.getId())) {
                return;
            }
            current.setEndDate(today());
            homeroomRepository.saveAndFlush(current);
        }
        if (teacher != null) {
            HomeroomAssignment next = new HomeroomAssignment();
            next.setClassRoom(classRoom);
            next.setTeacher(teacher);
            next.setStartDate(today());
            next.setRecordedBy(currentUserProvider.getUserIdOrNull());
            next.setRecordedAt(LocalDateTime.now(clock));
            homeroomRepository.save(next);
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
