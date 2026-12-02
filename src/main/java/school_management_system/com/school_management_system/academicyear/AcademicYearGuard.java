package school_management_system.com.school_management_system.academicyear;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.term.Term;

/** Records of a closed academic year are history: they can be read but not changed. */
@Component
public class AcademicYearGuard {

    private final AcademicYearRepository academicYearRepository;

    public AcademicYearGuard(AcademicYearRepository academicYearRepository) {
        this.academicYearRepository = academicYearRepository;
    }

    /**
     * Call inside the transaction that makes the change. The year stays share-locked
     * until that transaction ends, so it cannot be closed half-way through.
     */
    public void assertOpen(Term term) {
        if (term == null || term.getAcademicYear() == null) {
            return;
        }
        AcademicYear year = term.getAcademicYear();
        if (AcademicYearStatus.CLOSED.name().equals(academicYearRepository.lockStatusForShare(year.getId()))) {
            throw ApiException.conflict("The academic year " + year.getName()
                    + " is closed; its records can no longer be changed");
        }
    }
}
