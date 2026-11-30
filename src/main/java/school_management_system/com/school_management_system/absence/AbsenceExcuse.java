package school_management_system.com.school_management_system.absence;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.student.Student;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "absence_excuses")
public class AbsenceExcuse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id")
    private Student student;

    // The parent who wrote the note.
    @ManyToOne
    @JoinColumn(name = "guardian_id")
    private Guardian guardian;

    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;

    @Enumerated(EnumType.STRING)
    private AbsenceExcuseStatus status;

    private Long reviewerUserId;
    private String reviewNote;

    // How many ABSENT attendance records approval turned into EXCUSED.
    private Integer excusedAttendanceCount;

    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
}
