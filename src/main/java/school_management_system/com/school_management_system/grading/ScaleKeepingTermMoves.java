package school_management_system.com.school_management_system.grading;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.academicyear.TermMoveRule;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.term.Term;

/** Moving a term may switch the grading scale it is read with, which locked results forbid. */
@Component
class ScaleKeepingTermMoves implements TermMoveRule {

    private final GradingScaleRepository scaleRepository;
    private final LockedResults lockedResults;

    ScaleKeepingTermMoves(GradingScaleRepository scaleRepository, LockedResults lockedResults) {
        this.scaleRepository = scaleRepository;
        this.lockedResults = lockedResults;
    }

    @Override
    public void assertAllowed(Term term, Long targetYearId) {
        Long currentYearId = term.getAcademicYear() != null ? term.getAcademicYear().getId() : null;
        if (targetYearId.equals(currentYearId)) {
            return;
        }
        boolean ownScale = scaleRepository.findByAcademicYearId(targetYearId).isPresent()
                || currentYearId != null && scaleRepository.findByAcademicYearId(currentYearId).isPresent();
        if (ownScale && lockedResults.lockedTermsOfYear(currentYearId).contains(term.getId())) {
            throw ApiException.conflict("The term has locked grades and the move would change its grading scale; "
                    + "unlock them first");
        }
    }
}
