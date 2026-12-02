package school_management_system.com.school_management_system.grading;

import java.util.Set;

/** Which results are locked. Rules that would change how they read are refused. */
public interface LockedResults {

    /** Subjects with a locked grade in the term. */
    Set<Long> subjectsLockedInTerm(Long termId);

    /** Terms with a locked grade in the academic year; a null year means terms outside any year. */
    Set<Long> lockedTermsOfYear(Long academicYearId);
}
