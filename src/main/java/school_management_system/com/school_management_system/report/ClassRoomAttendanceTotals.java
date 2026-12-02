package school_management_system.com.school_management_system.report;

/** One row of a grouped attendance query. */
public interface ClassRoomAttendanceTotals {

    Long getClassRoomId();

    long getTotal();

    long getPresent();

    long getLate();

    long getExcused();
}
