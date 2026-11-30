package school_management_system.com.school_management_system.checkin;

public class NoOpenCheckInException extends RuntimeException {

    public NoOpenCheckInException() {
        super("You are not checked in, so there is nothing to check out of");
    }
}
