package school_management_system.com.school_management_system.attendance;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CurrentUserProvider currentUserProvider;

    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            EnrollmentRepository enrollmentRepository,
            CurrentUserProvider currentUserProvider) {
        this.attendanceRepository = attendanceRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public AttendanceResponse create(AttendanceRequest request) {
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherOwnsSubject(enrollment.getSubject());

        Attendance attendance = new Attendance();
        attendance.setEnrollment(enrollment);
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        return toResponse(saved);
    }

    @Override
    public List<AttendanceResponse> createBulk(BulkAttendanceRequest request) {
        List<Long> enrollmentIds = request.getEntries().stream()
                .map(BulkAttendanceEntry::getEnrollmentId)
                .toList();
        Map<Long, Enrollment> enrollmentsById = findEnrollments(enrollmentIds);
        Subject subject = assertSingleSubject(enrollmentsById.values());
        assertTeacherOwnsSubject(subject);

        List<Attendance> attendances = request.getEntries().stream()
                .map(entry -> {
                    Attendance attendance = new Attendance();
                    attendance.setEnrollment(enrollmentsById.get(entry.getEnrollmentId()));
                    attendance.setAttendanceDate(request.getAttendanceDate());
                    attendance.setStatus(entry.getStatus());
                    return attendance;
                })
                .toList();

        return attendanceRepository.saveAll(attendances).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public AttendanceResponse getById(Long id) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new AttendanceNotFoundException(id));
        assertCanAccess(attendance.getEnrollment().getStudent().getId());
        return toResponse(attendance);
    }

    @Override
    public PageResponse<AttendanceResponse> getAll(int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Attendance> attendancePage;
        if (currentUserProvider.isStudent()) {
            attendancePage = attendanceRepository.findByEnrollment_Student_Id(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            attendancePage = attendanceRepository.findByEnrollment_Student_IdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else {
            attendancePage = attendanceRepository.findAll(pageable);
        }
        Page<AttendanceResponse> responsePage = attendancePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public AttendanceResponse update(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new AttendanceNotFoundException(id));

        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherOwnsSubject(enrollment.getSubject());

        attendance.setEnrollment(enrollment);
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        attendanceRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own attendance records");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's attendance records");
        }
    }

    private void assertTeacherOwnsSubject(Subject subject) {
        if (currentUserProvider.isTeacher() && !currentUserProvider.teacherTeachesSubject(subject.getId())) {
            throw new AccessDeniedException("Teachers can only mark attendance for subjects they teach");
        }
    }

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
    }

    private Map<Long, Enrollment> findEnrollments(List<Long> enrollmentIds) {
        List<Enrollment> enrollments = enrollmentRepository.findAllById(enrollmentIds);
        if (enrollments.size() != enrollmentIds.stream().distinct().count()) {
            Set<Long> foundIds = enrollments.stream().map(Enrollment::getId).collect(Collectors.toSet());
            Long missingId = enrollmentIds.stream().filter(id -> !foundIds.contains(id)).findFirst().orElseThrow();
            throw new EnrollmentNotFoundException(missingId);
        }
        return enrollments.stream().collect(Collectors.toMap(Enrollment::getId, enrollment -> enrollment));
    }

    private Subject assertSingleSubject(Collection<Enrollment> enrollments) {
        Set<Long> subjectIds = enrollments.stream().map(e -> e.getSubject().getId()).collect(Collectors.toSet());
        if (subjectIds.size() != 1) {
            throw new BulkAttendanceSubjectMismatchException();
        }
        return enrollments.iterator().next().getSubject();
    }

    private AttendanceResponse toResponse(Attendance attendance) {
        AttendanceResponse response = new AttendanceResponse();
        response.setId(attendance.getId());

        Enrollment enrollment = attendance.getEnrollment();
        response.setEnrollmentId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        response.setAttendanceDate(attendance.getAttendanceDate());
        response.setStatus(attendance.getStatus());
        return response;
    }
}
