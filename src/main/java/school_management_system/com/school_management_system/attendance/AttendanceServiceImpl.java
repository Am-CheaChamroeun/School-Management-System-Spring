package school_management_system.com.school_management_system.attendance;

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
        Attendance attendance = new Attendance();
        attendance.setEnrollment(findEnrollment(request.getEnrollmentId()));
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        return toResponse(saved);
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
        Page<Attendance> attendancePage = currentUserProvider.isStudent()
                ? attendanceRepository.findByEnrollment_Student_Id(currentUserProvider.getOwnStudentId(), pageable)
                : attendanceRepository.findAll(pageable);
        Page<AttendanceResponse> responsePage = attendancePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public AttendanceResponse update(Long id, AttendanceRequest request) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new AttendanceNotFoundException(id));

        attendance.setEnrollment(findEnrollment(request.getEnrollmentId()));
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setStatus(request.getStatus());

        Attendance saved = attendanceRepository.save(attendance);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        attendanceRepository.deleteById(id);
    }

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own attendance records");
        }
    }

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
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
