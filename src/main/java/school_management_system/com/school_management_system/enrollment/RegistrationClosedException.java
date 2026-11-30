package school_management_system.com.school_management_system.enrollment;

public class RegistrationClosedException extends RuntimeException {

    public RegistrationClosedException() {
        super("Registration is not currently open for the active term");
    }
}
