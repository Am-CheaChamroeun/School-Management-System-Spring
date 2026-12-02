package school_management_system.com.school_management_system.academicyear;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select y from AcademicYear y where y.id = :id")
    Optional<AcademicYear> findByIdForUpdate(@Param("id") Long id);

    @Query(value = "SELECT status FROM academic_years WHERE id = :id FOR SHARE", nativeQuery = true)
    String lockStatusForShare(@Param("id") Long id);

    Optional<AcademicYear> findByStatus(AcademicYearStatus status);

    List<AcademicYear> findAllByOrderByStartDateAscIdAsc();
}
