package school_management_system.com.school_management_system.academicyear;

import school_management_system.com.school_management_system.term.Term;

/** A reason a term may not move into an academic year. */
public interface TermMoveRule {

    void assertAllowed(Term term, Long targetYearId);
}
