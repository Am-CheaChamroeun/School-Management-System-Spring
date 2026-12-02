package school_management_system.com.school_management_system.academicyear;

import java.util.List;

/** What stands in the way of closing a year, and what closing would change. */
public record ClosureCheckResponse(
        boolean canClose,
        List<String> blockers,
        long enrollmentsToComplete) {
}
