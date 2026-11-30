package school_management_system.com.school_management_system.leave;

public class LeaveRequestAlreadyDecidedException extends RuntimeException {

    public LeaveRequestAlreadyDecidedException(Long id, LeaveRequestStatus status) {
        super("Leave request " + id + " is already " + status + " and can no longer be changed");
    }
}
