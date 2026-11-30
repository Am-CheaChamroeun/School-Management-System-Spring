package school_management_system.com.school_management_system.rollover;

import java.util.List;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;

@Data
public class RolloverResponse {
    // false for a preview - nothing was changed.
    private boolean executed;
    private int promotedCount;
    private int graduatedCount;
    private int heldBackCount;
    // The rollover cycle (calendar year). Each student is processed at most once per cycle.
    private String cycle;
    // Students in the plan who were already handled this cycle and are left alone.
    private int alreadyProcessedCount;
    private List<ClassRoomMoveSummary> moves;
    private List<ClassRoomGraduationSummary> graduations;
    private List<StudentSummary> heldBackStudents;
    // Blocks execute: a target classroom would end up over its capacity.
    private List<CapacityIssue> capacityIssues;
    // Informational only, e.g. a classroom with students that the plan doesn't mention.
    private List<String> warnings;
}
