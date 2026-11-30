package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;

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

import school_management_system.com.school_management_system.grade.ExamType;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "assessment_weights")
public class AssessmentWeight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    private Long termId;
    private Long subjectId;

    @Enumerated(EnumType.STRING)
    private ExamType examType;

    private BigDecimal weight;
}
