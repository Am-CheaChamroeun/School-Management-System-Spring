package school_management_system.com.school_management_system.admission;

import jakarta.validation.constraints.Size;

public record DecisionRequest(@Size(max = 500) String note) {
}
