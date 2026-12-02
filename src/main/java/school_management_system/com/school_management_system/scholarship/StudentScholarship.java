package school_management_system.com.school_management_system.scholarship;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "student_scholarships")
public class StudentScholarship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scholarship_id")
    private Scholarship scholarship;

    private LocalDate validFrom;
    private LocalDate validTo;
    private Long assignedBy;
    private LocalDateTime assignedAt;
    private LocalDateTime revokedAt;
    private Long revokedBy;
    private String revokeReason;

    public boolean covers(LocalDate date) {
        return revokedAt == null && !date.isBefore(validFrom) && (validTo == null || !date.isAfter(validTo));
    }
}
