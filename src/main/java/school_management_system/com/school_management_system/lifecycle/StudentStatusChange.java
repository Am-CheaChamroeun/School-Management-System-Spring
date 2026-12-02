package school_management_system.com.school_management_system.lifecycle;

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

import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentStatus;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "student_status_history")
public class StudentStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id")
    private Student student;

    @Enumerated(EnumType.STRING)
    private StudentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private StudentStatus toStatus;

    private LocalDate effectiveDate;
    private String reason;
    private Long changedBy;
    private LocalDateTime changedAt;
}
