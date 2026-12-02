package school_management_system.com.school_management_system.grade;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum GradeStatus {
    /** Being prepared; students and parents cannot see it. */
    DRAFT,
    /** Waiting for an administrator to check it. */
    SUBMITTED,
    PUBLISHED,
    /** Final; it must be unlocked before any change. */
    LOCKED;

    /** The statuses students, parents, report cards and transcripts use. */
    public static final Set<GradeStatus> VISIBLE = Collections.unmodifiableSet(EnumSet.of(PUBLISHED, LOCKED));

    public boolean isVisible() {
        return VISIBLE.contains(this);
    }
}
