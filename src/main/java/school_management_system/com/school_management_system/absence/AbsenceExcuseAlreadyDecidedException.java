package school_management_system.com.school_management_system.absence;

public class AbsenceExcuseAlreadyDecidedException extends RuntimeException {

    public AbsenceExcuseAlreadyDecidedException(Long id, AbsenceExcuseStatus status) {
        super("Absence excuse " + id + " is already " + status + " and can no longer be changed");
    }
}
