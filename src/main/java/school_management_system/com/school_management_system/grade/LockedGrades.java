package school_management_system.com.school_management_system.grade;

import java.util.Set;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.grading.LockedResults;

@Component
class LockedGrades implements LockedResults {

    private final GradeRepository gradeRepository;

    LockedGrades(GradeRepository gradeRepository) {
        this.gradeRepository = gradeRepository;
    }

    @Override
    public Set<Long> subjectsLockedInTerm(Long termId) {
        return gradeRepository.findSubjectsWithLockedGrades(termId);
    }

    @Override
    public Set<Long> lockedTermsOfYear(Long academicYearId) {
        return gradeRepository.findTermsWithLockedGrades(academicYearId);
    }
}
