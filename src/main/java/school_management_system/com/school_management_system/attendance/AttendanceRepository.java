package school_management_system.com.school_management_system.attendance;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import school_management_system.com.school_management_system.report.ClassRoomAttendanceTotals;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Page<Attendance> findByEnrollment_Student_Id(Long studentId, Pageable pageable);

    Page<Attendance> findByEnrollment_Student_IdIn(Collection<Long> studentIds, Pageable pageable);

    long countByEnrollment_Student_Id(Long studentId);

    long countByEnrollment_Student_IdAndStatus(Long studentId, AttendanceStatus status);

    long countByAttendanceDateBetween(LocalDate startInclusive, LocalDate endInclusive);

    long countByAttendanceDateBetweenAndStatus(LocalDate startInclusive, LocalDate endInclusive, AttendanceStatus status);

    /** Grouped by the classroom recorded on each row, in one query for all classrooms. */
    @Query("""
            select r.classRoom.id as classRoomId,
                   count(r) as total,
                   count(case when r.status = 'PRESENT' then 1 end) as present,
                   count(case when r.status = 'LATE' then 1 end) as late,
                   count(case when r.status = 'EXCUSED' then 1 end) as excused
            from Attendance r
            where r.classRoom is not null and r.attendanceDate between :from and :to
            group by r.classRoom.id
            """)
    List<ClassRoomAttendanceTotals> summariseByClassRoom(@Param("from") LocalDate from, @Param("to") LocalDate to);

    List<Attendance> findByEnrollment_Student_IdAndAttendanceDateBetweenAndStatus(
            Long studentId, LocalDate startInclusive, LocalDate endInclusive, AttendanceStatus status);

    boolean existsByEnrollment_Id(Long enrollmentId);

    List<Attendance> findByEnrollment_IdInAndAttendanceDate(Collection<Long> enrollmentIds, LocalDate attendanceDate);

    boolean existsByEnrollment_IdAndAttendanceDate(Long enrollmentId, LocalDate attendanceDate);

    /** Records the teacher teaches, plus everything about their homeroom students. */
    @Query("""
            select r from Attendance r
            join r.enrollment e
            join e.student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where h.id = :teacherId
               or (e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
                   and (:subjectWide = true or exists (
                       select tt.id from Timetable tt
                       where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                             and (tt.validFrom is null or tt.validFrom <= :today)
                             and (tt.validTo is null or tt.validTo >= :today))))
            """)
    Page<Attendance> findVisibleToTeacher(
            @Param("teacherId") Long teacherId, @Param("subjectWide") boolean subjectWide, @Param("today") LocalDate today, Pageable pageable);

    long countByEnrollment_Student_IdAndEnrollment_Term_IdAndStatus(
            Long studentId, Long termId, AttendanceStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Attendance a where a.id = :id")
    Optional<Attendance> findByIdForUpdate(@Param("id") Long id);

    List<Attendance> findByEnrollment_Student_IdAndAttendanceDateBetweenOrderByAttendanceDateAscIdAsc(
            Long studentId, LocalDate from, LocalDate to);

    /** Rows of the classroom recorded on the day, wherever the students sit now. */
    @EntityGraph(attributePaths = {"enrollment", "enrollment.student", "enrollment.subject"})
    List<Attendance> findByClassRoom_IdAndAttendanceDateBetweenOrderByAttendanceDateAscIdAsc(
            Long classRoomId, LocalDate from, LocalDate to);

    /** Students at or over either threshold in a term; a null teacher means every student. */
    @Query("""
            select s.id as studentId, s.studentNumber as studentNumber, s.firstName as firstName,
                   s.lastName as lastName,
                   count(case when r.status = 'ABSENT' then 1 end) as absences,
                   count(case when r.status = 'LATE' then 1 end) as lates
            from Attendance r join r.enrollment e join e.student s
                 left join s.classRoom c left join c.homeroomTeacher h
            where e.term.id = :termId and (:everyone = true or h.id = :teacherId)
            group by s.id, s.studentNumber, s.firstName, s.lastName
            having count(case when r.status = 'ABSENT' then 1 end) >= :absenceThreshold
                or count(case when r.status = 'LATE' then 1 end) >= :lateThreshold
            order by count(case when r.status = 'ABSENT' then 1 end) desc, s.id
            """)
    List<AttendanceRisk> findAtRisk(@Param("termId") Long termId, @Param("everyone") boolean everyone,
            @Param("teacherId") Long teacherId, @Param("absenceThreshold") long absenceThreshold,
            @Param("lateThreshold") long lateThreshold);
}
