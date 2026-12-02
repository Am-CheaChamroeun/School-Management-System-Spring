package school_management_system.com.school_management_system.grade;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;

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

import school_management_system.com.school_management_system.classroom.ClassRoom;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import school_management_system.com.school_management_system.enrollment.Enrollment;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "grades")
public class Grade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "enrollment_id")
    private Enrollment enrollment;

    @Enumerated(EnumType.STRING)
    private ExamType examType;

    private Integer score;

    private LocalDate examDate;

    // The classroom the student was in when this was recorded, so later moves do
    // not rewrite past reports. Null for students without a classroom.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    // Set by migration V48 on historical duplicates; they are kept, not deleted.
    private boolean legacyDuplicate;

    @Enumerated(EnumType.STRING)
    private GradeStatus status = GradeStatus.PUBLISHED;

    private LocalDateTime publishedAt;
    private Long publishedBy;
    private String letterGrade;
    private BigDecimal gradePoint;
}
