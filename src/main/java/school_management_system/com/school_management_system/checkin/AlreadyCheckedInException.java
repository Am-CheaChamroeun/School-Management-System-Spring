package school_management_system.com.school_management_system.checkin;

public class AlreadyCheckedInException extends RuntimeException {

    public AlreadyCheckedInException() {
        super("You are already checked in - check out before checking in again");
    }
}
