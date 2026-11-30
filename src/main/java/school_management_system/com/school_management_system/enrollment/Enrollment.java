package school_management_system.com.school_management_system.enrollment;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.term.Term;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enrollments")
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne
    @JoinColumn(name = "subject_id")
    private Subject subject;

    // Nullable - enrollments created before the Term concept existed have no
    // term on them, and that's fine; only new enrollments are required to set one.
    @ManyToOne
    @JoinColumn(name = "term_id")
    private Term term;

    private LocalDate enrolledDate;

    @Enumerated(EnumType.STRING)
    private EnrollmentStatus status;

    // Copied from the subject when the student enrolled, so that renaming it or
    // changing its credits later does not rewrite transcripts and report cards.
    private String subjectCode;
    private String subjectName;
    private Integer credits;

    // Set by migration V60 on rows whose copy was taken later than the enrollment.
    private boolean snapshotBackfilled;

    @PrePersist
    void snapshotOnCreate() {
        if (credits == null) {
            takeSubjectSnapshot();
        }
    }

    /** Copies the subject's present details. Call again only if the subject itself changes. */
    public void takeSubjectSnapshot() {
        if (subject == null) {
            return;
        }
        subjectCode = subject.getCode();
        subjectName = subject.getName();
        credits = subject.getCredits() != null ? subject.getCredits() : 1;
        snapshotBackfilled = false;
    }

    /** The name this result is recorded under. */
    public String recordedSubjectName() {
        return subjectName != null ? subjectName : subject.getName();
    }

    public String recordedSubjectCode() {
        return subjectCode != null ? subjectCode : subject.getCode();
    }

    public int recordedCredits() {
        if (credits != null) {
            return credits;
        }
        return subject.getCredits() != null ? subject.getCredits() : 1;
    }
}
