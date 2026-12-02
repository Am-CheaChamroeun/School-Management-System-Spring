package school_management_system.com.school_management_system.grade;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import school_management_system.com.school_management_system.report.SubjectScoreTotals;

public interface GradeRepository extends JpaRepository<Grade, Long> {

    Page<Grade> findByEnrollment_Student_IdAndStatusIn(
            Long studentId, Collection<GradeStatus> statuses, Pageable pageable);

    Page<Grade> findByEnrollment_Student_IdInAndStatusIn(
            Collection<Long> studentIds, Collection<GradeStatus> statuses, Pageable pageable);

    Page<Grade> findByStatusIn(Collection<GradeStatus> statuses, Pageable pageable);

    List<Grade> findByEnrollment_IdInAndStatusInOrderByExamDateAscIdAsc(
            Collection<Long> enrollmentIds, Collection<GradeStatus> statuses);

    long countByEnrollment_Term_AcademicYear_IdAndStatusIn(Long academicYearId, Collection<GradeStatus> statuses);

    boolean existsByEnrollment_Id(Long enrollmentId);

    /** Subjects that have a locked grade in the term. */
    @Query("""
            select distinct g.enrollment.subject.id from Grade g
            where g.status = school_management_system.com.school_management_system.grade.GradeStatus.LOCKED
              and g.enrollment.term.id = :termId
            """)
    Set<Long> findSubjectsWithLockedGrades(@Param("termId") Long termId);

    /** Terms of the year that have a locked grade; with no year, terms outside any year. */
    @Query("""
            select distinct t.id from Grade g join g.enrollment e join e.term t left join t.academicYear y
            where g.status = school_management_system.com.school_management_system.grade.GradeStatus.LOCKED
              and (:yearId is null and y is null or y.id = :yearId)
            """)
    Set<Long> findTermsWithLockedGrades(@Param("yearId") Long yearId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Grade g where g.id = :id")
    Optional<Grade> findByIdForUpdate(@Param("id") Long id);

    @Query("select distinct g.enrollment.id from Grade g where g.enrollment.id in :enrollmentIds")
    Set<Long> findGradedEnrollmentIds(@Param("enrollmentIds") Collection<Long> enrollmentIds);

    boolean existsByEnrollment_IdAndExamTypeAndExamDateAndLegacyDuplicateFalse(
            Long enrollmentId, ExamType examType, LocalDate examDate);

    /** Uses the classroom recorded on each grade, so later promotions do not move past results. */
    @Query("""
            select s.id as subjectId, s.name as subjectName, avg(g.score) as averageScore, count(g) as gradeCount
            from Grade g join g.enrollment e join e.subject s
            where g.classRoom.id = :classRoomId
              and g.legacyDuplicate = false
              and g.status in (school_management_system.com.school_management_system.grade.GradeStatus.PUBLISHED,
                               school_management_system.com.school_management_system.grade.GradeStatus.LOCKED)
            group by s.id, s.name
            """)
    List<SubjectScoreTotals> summariseByClassRoom(@Param("classRoomId") Long classRoomId);

    /** Records the teacher teaches, plus everything about their homeroom students. */
    @Query("""
            select r from Grade r
            join r.enrollment e
            join e.student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where r.status in :statuses and (h.id = :teacherId
               or (e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
                   and (:subjectWide = true or exists (
                       select tt.id from Timetable tt
                       where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                             and (tt.validFrom is null or tt.validFrom <= :today)
                             and (tt.validTo is null or tt.validTo >= :today)))))
            """)
    Page<Grade> findVisibleToTeacher(
            @Param("teacherId") Long teacherId, @Param("subjectWide") boolean subjectWide, @Param("today") LocalDate today,
            @Param("statuses") Collection<GradeStatus> statuses, Pageable pageable);

    /** Drafts the teacher may submit: their subject, in a class assigned to them. */
    @Query("""
            select count(g) from Grade g
            join g.enrollment e
            join e.student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where g.status = school_management_system.com.school_management_system.grade.GradeStatus.DRAFT
              and e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
              and (:subjectWide = true or h.id = :teacherId or exists (
                      select tt.id from Timetable tt
                      where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                            and (tt.validFrom is null or tt.validFrom <= :today)
                            and (tt.validTo is null or tt.validTo >= :today)))
            """)
    long countDraftsRecordableBy(@Param("teacherId") Long teacherId,
            @Param("subjectWide") boolean subjectWide, @Param("today") LocalDate today);
}
