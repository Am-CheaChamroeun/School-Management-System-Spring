package school_management_system.com.school_management_system.rollover;

public class RolloverCapacityExceededException extends RuntimeException {

    public RolloverCapacityExceededException(int classRoomCount) {
        super("Rollover would put " + classRoomCount + " classroom" + (classRoomCount == 1 ? "" : "s")
                + " over capacity - run the preview to see which, then adjust the plan or the capacities");
    }
}
