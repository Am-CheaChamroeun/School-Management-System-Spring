package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** The link between a marked submission and the grade made from it. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "assignment_grades")
public class AssignmentGrade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long submissionId;
    private Long gradeId;

    /** The assignment mark the grade was last made from. */
    private BigDecimal sourceScore;

    private Long syncedBy;
    private LocalDateTime syncedAt;
}
