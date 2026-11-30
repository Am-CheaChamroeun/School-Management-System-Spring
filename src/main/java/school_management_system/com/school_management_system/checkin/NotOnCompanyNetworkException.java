package school_management_system.com.school_management_system.checkin;

public class NotOnCompanyNetworkException extends RuntimeException {

    public NotOnCompanyNetworkException() {
        super("You must be connected to the company network to check in or check out");
    }
}
