package school_management_system.com.school_management_system.lifecycle;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.auth.AccountAccess;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.classroom.ClassRoomSeats;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.term.Term;

@Service
public class StudentLifecycleServiceImpl implements StudentLifecycleService {

    private final StudentRepository studentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentStatusChangeRepository statusRepository;
    private final ClassRoomMembershipRepository membershipRepository;
    private final HomeroomAssignmentRepository homeroomRepository;
    private final LifecycleRecorder recorder;
    private final ClassRoomSeats seats;
    private final AccountAccess accountAccess;
    private final CurrentUserProvider currentUserProvider;

    public StudentLifecycleServiceImpl(
            StudentRepository studentRepository,
            ClassRoomRepository classRoomRepository,
            EnrollmentRepository enrollmentRepository,
            StudentStatusChangeRepository statusRepository,
            ClassRoomMembershipRepository membershipRepository,
            HomeroomAssignmentRepository homeroomRepository,
            LifecycleRecorder recorder,
            ClassRoomSeats seats,
            AccountAccess accountAccess,
            CurrentUserProvider currentUserProvider) {
        this.studentRepository = studentRepository;
        this.classRoomRepository = classRoomRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.statusRepository = statusRepository;
        this.membershipRepository = membershipRepository;
        this.homeroomRepository = homeroomRepository;
        this.recorder = recorder;
        this.seats = seats;
        this.accountAccess = accountAccess;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional
    public StudentHistoryResponse withdraw(Long studentId, WithdrawRequest request) {
        Student student = lock(studentId);
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw ApiException.conflict("Only an active student can be withdrawn");
        }
        recorder.movedTo(student, null, request.effectiveDate(), request.reason());
        student.setClassRoom(null);
        student.setStatus(StudentStatus.WITHDRAWN);
        recorder.statusChanged(student, StudentStatus.ACTIVE, request.effectiveDate(), request.reason());
        // Grades and attendance stay. A term that had already ended was completed, not dropped.
        LocalDate leftOn = recorder.effectiveOn(request.effectiveDate());
        enrollmentRepository.findByStudent_IdAndStatus(studentId, EnrollmentStatus.ACTIVE)
                .forEach(enrollment -> enrollment.setStatus(
                        enrollment.getTerm() != null
                                && enrollment.getTerm().getEndDate().isBefore(leftOn)
                                ? EnrollmentStatus.COMPLETED
                                : EnrollmentStatus.DROPPED));
        accountAccess.disable(student.getUser());
        return history(student);
    }

    @Override
    @Transactional
    public StudentHistoryResponse reactivate(Long studentId, ReactivateRequest request) {
        Student student = lock(studentId);
        if (student.getStatus() != StudentStatus.WITHDRAWN) {
            throw ApiException.conflict("Only a withdrawn student can be reactivated");
        }
        ClassRoom target = request.classRoomId() != null ? seats.claim(request.classRoomId()) : null;
        student.setStatus(StudentStatus.ACTIVE);
        student.setClassRoom(target);
        recorder.statusChanged(student, StudentStatus.WITHDRAWN, request.effectiveDate(), request.reason());
        recorder.movedTo(student, target, request.effectiveDate(), request.reason());
        accountAccess.enable(student.getUser());
        return history(student);
    }

    @Override
    @Transactional
    public StudentHistoryResponse transfer(Long studentId, TransferRequest request) {
        Student student = lock(studentId);
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw ApiException.conflict("Only an active student can be transferred");
        }
        if (student.getClassRoom() != null && student.getClassRoom().getId().equals(request.classRoomId())) {
            throw ApiException.conflict("The student is already in that classroom");
        }
        ClassRoom target = seats.claim(request.classRoomId());
        recorder.movedTo(student, target, request.effectiveDate(), request.reason());
        student.setClassRoom(target);
        return history(student);
    }

    @Override
    @Transactional(readOnly = true)
    public StudentHistoryResponse getHistory(Long studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
        return history(student);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HomeroomHistoryEntry> getHomeroomHistory(Long classRoomId) {
        if (!classRoomRepository.existsById(classRoomId)) {
            throw new ClassRoomNotFoundException(classRoomId);
        }
        return homeroomRepository.findByClassRoom_IdOrderByIdAsc(classRoomId).stream()
                .map(row -> new HomeroomHistoryEntry(
                        new TeacherSummary(row.getTeacher().getId(), row.getTeacher().getFirstName(),
                                row.getTeacher().getLastName()),
                        row.getStartDate(), row.getEndDate(), row.isBackfilled()))
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private Student lock(Long studentId) {
        return studentRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private StudentHistoryResponse history(Student student) {
        Long id = student.getId();
        return new StudentHistoryResponse(
                id,
                student.getStudentNumber(),
                student.getStatus(),
                statusRepository.findByStudent_IdOrderByIdAsc(id).stream()
                        .map(row -> new StudentHistoryResponse.StatusEntry(
                                row.getFromStatus(), row.getToStatus(), row.getEffectiveDate(), row.getReason()))
                        .toList(),
                membershipRepository.findByStudent_IdOrderByIdAsc(id).stream()
                        .map(row -> new StudentHistoryResponse.ClassRoomEntry(
                                row.getClassRoom().getId(), row.getClassRoom().getName(), row.getStartDate(),
                                row.getEndDate(), row.getStartReason(), row.getEndReason(), row.isBackfilled()))
                        .toList(),
                enrollmentRepository.findByStudent_IdOrderByIdAsc(id).stream()
                        .map(this::toEntry)
                        .toList());
    }

    private StudentHistoryResponse.EnrollmentEntry toEntry(Enrollment enrollment) {
        Term term = enrollment.getTerm();
        return new StudentHistoryResponse.EnrollmentEntry(
                enrollment.getId(),
                enrollment.getSubject().getName(),
                term != null ? term.getName() : null,
                term != null && term.getAcademicYear() != null ? term.getAcademicYear().getName() : null,
                enrollment.getStatus(),
                enrollment.getEnrolledDate());
    }
}
