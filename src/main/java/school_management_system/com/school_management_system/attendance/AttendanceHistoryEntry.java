package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "attendance_history")
public class AttendanceHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private Long attendanceId;
    private Long enrollmentId;

    @Enumerated(EnumType.STRING)
    private AttendanceAction action;

    private LocalDate oldDate;
    private LocalDate newDate;

    @Enumerated(EnumType.STRING)
    private AttendanceStatus oldStatus;

    @Enumerated(EnumType.STRING)
    private AttendanceStatus newStatus;

    private String reason;
    private Long changedBy;
    private LocalDateTime changedAt;
}
