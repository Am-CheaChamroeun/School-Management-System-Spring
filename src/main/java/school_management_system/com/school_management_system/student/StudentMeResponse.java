package school_management_system.com.school_management_system.student;

import java.util.List;

import lombok.Data;
import school_management_system.com.school_management_system.grade.GradeResponse;
import school_management_system.com.school_management_system.invoice.InvoiceResponse;
import school_management_system.com.school_management_system.timetable.TimetableResponse;

@Data
public class StudentMeResponse {
    private StudentResponse profile;
    private List<TimetableResponse> weeklyTimetable;
    private List<GradeResponse> recentGrades;
    private Double attendanceRate;
    private List<InvoiceResponse> outstandingInvoices;
}
