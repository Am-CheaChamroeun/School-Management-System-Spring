package school_management_system.com.school_management_system.grade;

import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.academicyear.ClosureRule;

@Component
class UnpublishedGradesRule implements ClosureRule {

    private final GradeRepository gradeRepository;

    UnpublishedGradesRule(GradeRepository gradeRepository) {
        this.gradeRepository = gradeRepository;
    }

    @Override
    public Optional<String> blocker(Long academicYearId) {
        long waiting = gradeRepository.countByEnrollment_Term_AcademicYear_IdAndStatusIn(
                academicYearId, Set.of(GradeStatus.DRAFT, GradeStatus.SUBMITTED));
        return waiting == 0 ? Optional.empty() : Optional.of(waiting + " grade(s) are not published");
    }
}
