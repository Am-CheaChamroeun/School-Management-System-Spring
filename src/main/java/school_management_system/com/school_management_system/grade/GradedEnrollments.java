package school_management_system.com.school_management_system.grade;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRecords;

@Component
class GradedEnrollments implements EnrollmentRecords {

    private final GradeRepository gradeRepository;

    GradedEnrollments(GradeRepository gradeRepository) {
        this.gradeRepository = gradeRepository;
    }

    @Override
    public void assertNone(Long enrollmentId) {
        if (gradeRepository.existsByEnrollment_Id(enrollmentId)) {
            throw ApiException.conflict("This enrollment has grades, so its student, subject and term "
                    + "cannot change; create a new enrollment instead");
        }
    }
}
