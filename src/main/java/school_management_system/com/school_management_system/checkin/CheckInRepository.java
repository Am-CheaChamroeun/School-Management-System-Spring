package school_management_system.com.school_management_system.checkin;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    /** The one open session; extra historical ones are ignored. */
    @Query("select c from CheckIn c where c.student.id = :studentId and c.checkOutTime is null "
            + "and c.legacyDuplicate = false")
    Optional<CheckIn> findByStudent_IdAndCheckOutTimeIsNull(@Param("studentId") Long studentId);

    @Query("select c from CheckIn c where c.teacher.id = :teacherId and c.checkOutTime is null "
            + "and c.legacyDuplicate = false")
    Optional<CheckIn> findByTeacher_IdAndCheckOutTimeIsNull(@Param("teacherId") Long teacherId);

    Page<CheckIn> findByStudent_Id(Long studentId, Pageable pageable);

    Page<CheckIn> findByTeacher_Id(Long teacherId, Pageable pageable);
}
