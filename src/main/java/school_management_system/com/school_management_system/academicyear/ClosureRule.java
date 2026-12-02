package school_management_system.com.school_management_system.academicyear;

import java.util.Optional;

/** Another module's reason why a year cannot be closed yet. */
public interface ClosureRule {

    /** Empty when this rule has no objection. */
    Optional<String> blocker(Long academicYearId);
}
