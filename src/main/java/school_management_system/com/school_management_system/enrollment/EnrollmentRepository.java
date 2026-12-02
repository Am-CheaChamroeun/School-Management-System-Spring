package school_management_system.com.school_management_system.enrollment;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    List<Enrollment> findByTerm_AcademicYear_IdAndStatus(Long academicYearId, EnrollmentStatus status);

    long countByTerm_AcademicYear_IdAndStatus(Long academicYearId, EnrollmentStatus status);

    List<Enrollment> findByStudent_ClassRoom_IdAndSubject_IdAndStatusOrderByIdAsc(
            Long classRoomId, Long subjectId, EnrollmentStatus status);

    List<Enrollment> findByStudent_IdAndSubject_IdAndStatusOrderByIdDesc(
            Long studentId, Long subjectId, EnrollmentStatus status);

    List<Enrollment> findByStudent_IdOrderByIdAsc(Long studentId);

    Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

    Page<Enrollment> findByStudent_IdIn(Collection<Long> studentIds, Pageable pageable);

    /**
     * Enrollments a teacher is responsible for: a subject they are qualified in,
     * for a class they are assigned to (homeroom or timetable), or any class in
     * subject-wide mode.
     */
    @Query("""
            select e from Enrollment e
            join e.student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where e.status = :status and e.term.id = :termId
              and e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
              and (:subjectWide = true or h.id = :teacherId or exists (
                      select tt.id from Timetable tt
                      where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                             and (tt.validFrom is null or tt.validFrom <= :today)
                             and (tt.validTo is null or tt.validTo >= :today)))
            """)
    List<Enrollment> findForTeacher(
            @Param("teacherId") Long teacherId,
            @Param("subjectWide") boolean subjectWide, @Param("today") LocalDate today,
            @Param("status") EnrollmentStatus status,
            @Param("termId") Long termId);

    long countByStatusAndTerm_Id(EnrollmentStatus status, Long termId);

    List<Enrollment> findByStudent_ClassRoom_Id(Long classRoomId);

    List<Enrollment> findByStudent_IdAndTerm_Id(Long studentId, Long termId);

    boolean existsByStudent_IdAndSubject_IdAndTerm_Id(Long studentId, Long subjectId, Long termId);

    List<Enrollment> findByStudent_IdAndStatus(Long studentId, EnrollmentStatus status);

    boolean existsByStudent_IdAndSubject_IdAndStatus(Long studentId, Long subjectId, EnrollmentStatus status);

    @Query("""
            select distinct e.student.user.id from Enrollment e
            where e.subject.id = :subjectId and e.status = :status and e.student.user is not null
            """)
    List<Long> findRecipientUserIds(
            @Param("subjectId") Long subjectId, @Param("status") EnrollmentStatus status);
}
