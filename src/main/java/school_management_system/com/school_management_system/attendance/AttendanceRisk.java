package school_management_system.com.school_management_system.attendance;

public interface AttendanceRisk {

    Long getStudentId();

    String getStudentNumber();

    String getFirstName();

    String getLastName();

    long getAbsences();

    long getLates();
}
