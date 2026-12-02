package school_management_system.com.school_management_system.attendancecorrection;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.user.Role;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "attendance_corrections")
public class AttendanceCorrection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // Null once the record it refers to has been deleted.
    private Long attendanceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id")
    private Enrollment enrollment;

    private LocalDate attendanceDate;

    @Enumerated(EnumType.STRING)
    private AttendanceStatus statusAtRequest;

    @Enumerated(EnumType.STRING)
    private AttendanceStatus requestedStatus;

    private String reason;

    @Enumerated(EnumType.STRING)
    private CorrectionStatus status;

    private Long requestedBy;

    @Enumerated(EnumType.STRING)
    private Role requestedByRole;

    private LocalDateTime createdAt;
    private Long reviewedBy;
    private String reviewNote;
    private LocalDateTime decidedAt;
}
