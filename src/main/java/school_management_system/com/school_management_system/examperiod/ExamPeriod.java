package school_management_system.com.school_management_system.examperiod;

import java.time.LocalDate;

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
import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.term.Term;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exam_periods")
public class ExamPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "term_id")
    private Term term;

    @Enumerated(EnumType.STRING)
    private ExamType examType;

    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
}
