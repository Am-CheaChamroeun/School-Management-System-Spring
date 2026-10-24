package school_management_system.com.school_management_system.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private TermRepository termRepository;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @Test
    void shouldBuildAdminDashboard() {
        Invoice overdueA = new Invoice();
        overdueA.setId(1L);
        overdueA.setAmount(new BigDecimal("150.00"));
        overdueA.setStatus(InvoiceStatus.OVERDUE);

        Invoice overdueB = new Invoice();
        overdueB.setId(2L);
        overdueB.setAmount(new BigDecimal("75.50"));
        overdueB.setStatus(InvoiceStatus.OVERDUE);

        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate endOfWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);

        when(studentRepository.countByStatus(StudentStatus.ACTIVE)).thenReturn(120L);
        when(teacherRepository.count()).thenReturn(15L);
        when(classRoomRepository.count()).thenReturn(8L);
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(enrollmentRepository.countByStatusAndTerm_Id(EnrollmentStatus.ACTIVE, 5L)).thenReturn(300L);
        when(invoiceRepository.findByStatus(InvoiceStatus.OVERDUE)).thenReturn(List.of(overdueA, overdueB));
        when(attendanceRepository.countByAttendanceDateBetween(startOfWeek, endOfWeek)).thenReturn(100L);
        when(attendanceRepository.countByAttendanceDateBetweenAndStatus(startOfWeek, endOfWeek, AttendanceStatus.PRESENT))
                .thenReturn(92L);

        AdminDashboardResponse result = dashboardService.getAdminDashboard();

        assertThat(result.getTotalStudents()).isEqualTo(120L);
        assertThat(result.getTotalTeachers()).isEqualTo(15L);
        assertThat(result.getTotalClassRooms()).isEqualTo(8L);
        assertThat(result.getActiveEnrollments()).isEqualTo(300L);
        assertThat(result.getOverdueInvoiceCount()).isEqualTo(2L);
        assertThat(result.getOverdueInvoiceTotalAmount()).isEqualByComparingTo("225.50");
        assertThat(result.getWeeklyAttendanceRate()).isEqualTo(92.0);
    }

    @Test
    void shouldReturnZeroActiveEnrollmentsWhenNoCurrentTermIsSet() {
        when(studentRepository.countByStatus(StudentStatus.ACTIVE)).thenReturn(0L);
        when(teacherRepository.count()).thenReturn(0L);
        when(classRoomRepository.count()).thenReturn(0L);
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());
        when(invoiceRepository.findByStatus(InvoiceStatus.OVERDUE)).thenReturn(List.of());
        when(attendanceRepository.countByAttendanceDateBetween(any(), any())).thenReturn(0L);

        AdminDashboardResponse result = dashboardService.getAdminDashboard();

        assertThat(result.getActiveEnrollments()).isEqualTo(0L);
    }

    @Test
    void shouldReturnNullAttendanceRateWhenNoRecordsThisWeek() {
        when(studentRepository.countByStatus(StudentStatus.ACTIVE)).thenReturn(0L);
        when(teacherRepository.count()).thenReturn(0L);
        when(classRoomRepository.count()).thenReturn(0L);
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());
        when(invoiceRepository.findByStatus(InvoiceStatus.OVERDUE)).thenReturn(List.of());
        when(attendanceRepository.countByAttendanceDateBetween(any(), any())).thenReturn(0L);

        AdminDashboardResponse result = dashboardService.getAdminDashboard();

        assertThat(result.getWeeklyAttendanceRate()).isNull();
        assertThat(result.getOverdueInvoiceTotalAmount()).isEqualByComparingTo("0");
    }
}
