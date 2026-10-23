package school_management_system.com.school_management_system.dashboard;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class AdminDashboardResponse {
    private long totalStudents;
    private long totalTeachers;
    private long totalClassRooms;
    private long activeEnrollments;
    private long overdueInvoiceCount;
    private BigDecimal overdueInvoiceTotalAmount;
    private Double weeklyAttendanceRate;
}
