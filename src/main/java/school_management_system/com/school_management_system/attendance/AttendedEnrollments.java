package school_management_system.com.school_management_system.attendance;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRecords;

@Component
class AttendedEnrollments implements EnrollmentRecords {

    private final AttendanceRepository attendanceRepository;

    AttendedEnrollments(AttendanceRepository attendanceRepository) {
        this.attendanceRepository = attendanceRepository;
    }

    @Override
    public void assertNone(Long enrollmentId) {
        if (attendanceRepository.existsByEnrollment_Id(enrollmentId)) {
            throw ApiException.conflict("This enrollment has attendance records, so its student, subject and "
                    + "term cannot change; create a new enrollment instead");
        }
    }
}
