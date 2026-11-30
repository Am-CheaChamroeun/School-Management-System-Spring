package school_management_system.com.school_management_system.checkin;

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
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.user.Role;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "check_ins")
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private Role requesterRole;

    @ManyToOne
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    private LocalDateTime checkInTime;
    private String checkInIpAddress;

    private LocalDateTime checkOutTime;
    private String checkOutIpAddress;

    // Set by migration V48 on extra open sessions; they are kept but ignored.
    private boolean legacyDuplicate;
}
