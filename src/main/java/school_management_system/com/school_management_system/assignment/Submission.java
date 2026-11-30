package school_management_system.com.school_management_system.assignment;

import java.time.LocalDate;
import java.math.BigDecimal;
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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "submissions")
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne
    @JoinColumn(name = "student_id")
    private Student student;

    private String content;
    private LocalDateTime submittedAt;

    @Enumerated(EnumType.STRING)
    private SubmissionStatus status;

    @Enumerated(EnumType.STRING)
    private ReviewState reviewState = ReviewState.SUBMITTED;

    private int attempt = 1;
    private BigDecimal score;
    private String feedback;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;

    /** Deadline for another attempt, when the teacher set one. */
    private LocalDate resubmitBy;

    /** The date after which handing in counts as late. */
    public LocalDate deadline() {
        return resubmitBy != null ? resubmitBy : assignment.getDueDate();
    }
}
