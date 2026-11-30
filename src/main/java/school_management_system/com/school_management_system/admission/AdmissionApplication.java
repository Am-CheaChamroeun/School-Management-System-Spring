package school_management_system.com.school_management_system.admission;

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

import school_management_system.com.school_management_system.academicyear.AcademicYear;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "admission_applications")
public class AdmissionApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_year_id")
    private AcademicYear academicYear;

    private String firstName;
    private String lastName;
    private String email;
    private LocalDate dateOfBirth;
    private String phoneNumber;
    private Integer desiredGradeLevel;
    private String guardianName;
    private String guardianRelationship;
    private String guardianPhoneNumber;
    private String notes;

    @Enumerated(EnumType.STRING)
    private AdmissionStatus status = AdmissionStatus.SUBMITTED;

    private String reviewNote;
    private Long reviewedBy;
    private LocalDateTime decidedAt;
    private Long studentId;
    private LocalDateTime createdAt;
}
