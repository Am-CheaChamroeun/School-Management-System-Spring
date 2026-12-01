package school_management_system.com.school_management_system.student;

import java.time.LocalDate;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.id = :id")
    Optional<Student> findByIdForUpdate(@Param("id") Long id);

    boolean existsByEmailIgnoreCase(String email);

    /** Which of these lower-case emails a student already has. */
    @Query("select lower(s.email) from Student s where lower(s.email) in :emails")
    Set<String> findEmailsInUse(@Param("emails") Collection<String> emails);

    @Query("""
            select s from Student s left join fetch s.classRoom c
            where (:status is null or s.status = :status)
              and (:classRoomId is null or c.id = :classRoomId)
            order by s.id
            """)
    List<Student> findForExport(@Param("status") StudentStatus status, @Param("classRoomId") Long classRoomId);

    Optional<Student> findByUserId(Long userId);

    List<Student> findByClassRoom_GradeLevel(Integer gradeLevel);

    List<Student> findByClassRoom_Id(Long classRoomId);

    long countByClassRoom_Id(Long classRoomId);

    @Query("select s.classRoom.id as classRoomId, count(s) as studentCount from Student s "
            + "where s.classRoom is not null group by s.classRoom.id")
    List<ClassRoomHeadcount> countPerClassRoom();

    Page<Student> findByStatus(StudentStatus status, Pageable pageable);

    long countByStatus(StudentStatus status);

    /**
     * Homeroom students, plus students in a classroom the teacher has a timetable
     * slot with. In subject-wide mode, students enrolled in the teacher's
     * subjects instead of the timetable rule.
     */
    @Query("""
            select s.id from Student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where h.id = :teacherId
               or (:subjectWide = false and exists (
                       select tt.id from Timetable tt where tt.classRoom = c and tt.teacher.id = :teacherId
                             and (tt.validFrom is null or tt.validFrom <= :today)
                             and (tt.validTo is null or tt.validTo >= :today)))
               or (:subjectWide = true and exists (
                       select e.id from Enrollment e where e.student = s and e.subject.id in (
                           select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)))
            """)
    Set<Long> findIdsVisibleToTeacher(@Param("teacherId") Long teacherId, @Param("subjectWide") boolean subjectWide,
            @Param("today") LocalDate today);

    Page<Student> findByIdIn(Collection<Long> ids, Pageable pageable);

    Page<Student> findByIdInAndStatus(Collection<Long> ids, StudentStatus status, Pageable pageable);
}
