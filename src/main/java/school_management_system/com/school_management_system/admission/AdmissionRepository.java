package school_management_system.com.school_management_system.admission;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdmissionRepository extends JpaRepository<AdmissionApplication, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AdmissionApplication a where a.id = :id")
    Optional<AdmissionApplication> findByIdForUpdate(@Param("id") Long id);

    Page<AdmissionApplication> findByStatus(AdmissionStatus status, Pageable pageable);
}
