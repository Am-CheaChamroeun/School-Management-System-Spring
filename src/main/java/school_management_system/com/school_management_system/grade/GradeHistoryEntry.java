package school_management_system.com.school_management_system.grade;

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
@Table(name = "grade_history")
public class GradeHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private Long gradeId;
    private Long enrollmentId;

    @Enumerated(EnumType.STRING)
    private GradeAction action;

    private Integer oldScore;
    private Integer newScore;

    @Enumerated(EnumType.STRING)
    private GradeStatus oldStatus;

    @Enumerated(EnumType.STRING)
    private GradeStatus newStatus;

    private String reason;
    private Long changedBy;
    private LocalDateTime changedAt;
}
