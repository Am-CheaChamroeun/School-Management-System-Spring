package school_management_system.com.school_management_system.attendancecorrection;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceCorrectionRepository extends JpaRepository<AttendanceCorrection, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from AttendanceCorrection c where c.id = :id")
    Optional<AttendanceCorrection> findByIdForUpdate(@Param("id") Long id);

    boolean existsByAttendanceIdAndStatus(Long attendanceId, CorrectionStatus status);

    List<AttendanceCorrection> findByAttendanceIdAndStatus(Long attendanceId, CorrectionStatus status);

    Page<AttendanceCorrection> findByStatusIn(Collection<CorrectionStatus> statuses, Pageable pageable);

    Page<AttendanceCorrection> findByEnrollment_Student_IdInAndStatusIn(
            Collection<Long> studentIds, Collection<CorrectionStatus> statuses, Pageable pageable);

    /** A teacher's own requests, those of their homeroom, and those for lessons they teach. */
    @Query("""
            select r from AttendanceCorrection r
            join r.enrollment e
            join e.student s
            left join s.classRoom c
            left join c.homeroomTeacher h
            where r.status in :statuses and (r.requestedBy = :userId or h.id = :teacherId
               or (e.subject.id in (select sub.id from Teacher t join t.subjects sub where t.id = :teacherId)
                   and (:subjectWide = true or exists (
                       select tt.id from Timetable tt
                       where tt.teacher.id = :teacherId and tt.subject = e.subject and tt.classRoom = c
                             and (tt.validFrom is null or tt.validFrom <= :today)
                             and (tt.validTo is null or tt.validTo >= :today)))))
            """)
    Page<AttendanceCorrection> findVisibleToTeacher(@Param("teacherId") Long teacherId,
            @Param("userId") Long userId, @Param("subjectWide") boolean subjectWide, @Param("today") LocalDate today,
            @Param("statuses") Collection<CorrectionStatus> statuses, Pageable pageable);
}
