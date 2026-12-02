package school_management_system.com.school_management_system.dashboard;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.invoice.InvoiceTotals;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassRoomRepository classRoomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final AttendanceRepository attendanceRepository;
    private final TermRepository termRepository;
    private final Clock clock;

    public DashboardServiceImpl(
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            ClassRoomRepository classRoomRepository,
            EnrollmentRepository enrollmentRepository,
            InvoiceRepository invoiceRepository,
            AttendanceRepository attendanceRepository,
            TermRepository termRepository,
            Clock clock) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.classRoomRepository = classRoomRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.invoiceRepository = invoiceRepository;
        this.attendanceRepository = attendanceRepository;
        this.termRepository = termRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardResponse getAdminDashboard() {
        InvoiceTotals overdue = invoiceRepository.totalsByStatus(InvoiceStatus.OVERDUE);

        AdminDashboardResponse response = new AdminDashboardResponse();
        response.setTotalStudents(studentRepository.countByStatus(StudentStatus.ACTIVE));
        response.setTotalTeachers(teacherRepository.count());
        response.setTotalClassRooms(classRoomRepository.count());
        response.setActiveEnrollments(countActiveEnrollmentsThisTerm());
        response.setOverdueInvoiceCount(overdue.count());
        response.setOverdueInvoiceTotalAmount(overdue.balance());
        response.setWeeklyAttendanceRate(computeWeeklyAttendanceRate());
        return response;
    }

    //   ========================= Private Helper Methods ========================

    private long countActiveEnrollmentsThisTerm() {
        Optional<Term> currentTerm = termRepository.findByCurrentTrue();
        return currentTerm
                .map(term -> enrollmentRepository.countByStatusAndTerm_Id(EnrollmentStatus.ACTIVE, term.getId()))
                .orElse(0L);
    }

    private Double computeWeeklyAttendanceRate() {
        LocalDate today = LocalDate.now(clock);
        LocalDate startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate endOfWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        long total = attendanceRepository.countByAttendanceDateBetween(startOfWeek, endOfWeek);
        if (total == 0) {
            return null;
        }
        long present = attendanceRepository.countByAttendanceDateBetweenAndStatus(
                startOfWeek, endOfWeek, AttendanceStatus.PRESENT);
        return Math.round((present * 10000.0 / total)) / 100.0;
    }
}
