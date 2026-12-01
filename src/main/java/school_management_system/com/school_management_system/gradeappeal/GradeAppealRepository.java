package school_management_system.com.school_management_system.gradeappeal;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GradeAppealRepository extends JpaRepository<GradeAppeal, Long> {

    boolean existsByGradeIdAndStatus(Long gradeId, GradeAppealStatus status);

    Page<GradeAppeal> findByStatusIn(Collection<GradeAppealStatus> statuses, Pageable pageable);

    Page<GradeAppeal> findByStudentIdInAndStatusIn(
            Collection<Long> studentIds, Collection<GradeAppealStatus> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from GradeAppeal a where a.id = :id")
    Optional<GradeAppeal> findByIdForUpdate(@Param("id") Long id);

    /** Appeals the teacher may decide: their subject, in a class assigned to them. */
    @Query("""
            select a from GradeAppeal a
            where a.status in :statuses and exists (
                    select g.id from Grade g
                    join g.enrollment e
                    join e.student s
                    left join s.classRoom c
                    left join c.homeroomTeacher h
                    where g.id = a.gradeId
                      and e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
                      and (:subjectWide = true or h.id = :teacherId or exists (
                              select tt.id from Timetable tt
                              where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                                    and (tt.validFrom is null or tt.validFrom <= :today)
                                    and (tt.validTo is null or tt.validTo >= :today))))
            """)
    Page<GradeAppeal> findDecidableByTeacher(
            @Param("teacherId") Long teacherId, @Param("subjectWide") boolean subjectWide,
            @Param("today") LocalDate today, @Param("statuses") Collection<GradeAppealStatus> statuses,
            Pageable pageable);
}
