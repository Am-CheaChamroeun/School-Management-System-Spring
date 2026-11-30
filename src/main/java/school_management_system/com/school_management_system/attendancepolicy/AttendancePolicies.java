package school_management_system.com.school_management_system.attendancepolicy;

import java.util.OptionalInt;

import org.springframework.stereotype.Component;

/** The attendance rules in force. */
@Component
public class AttendancePolicies {

    private final AttendancePolicyRepository repository;

    public AttendancePolicies(AttendancePolicyRepository repository) {
        this.repository = repository;
    }

    public AttendancePolicy current() {
        return repository.findById(1).orElseGet(AttendancePolicy::new);
    }

    /** How many days a teacher may still change a record; empty means no limit. */
    public OptionalInt teacherEditWindowDays() {
        Integer days = current().getTeacherEditWindowDays();
        return days == null ? OptionalInt.empty() : OptionalInt.of(days);
    }
}
