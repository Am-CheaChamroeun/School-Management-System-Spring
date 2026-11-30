package school_management_system.com.school_management_system.term;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TermRepository extends JpaRepository<Term, Long> {

    List<Term> findByAcademicYear_IdOrderByStartDateAscIdAsc(Long academicYearId);

    Optional<Term> findByCurrentTrue();

    /** Held until the transaction ends: activations run one at a time. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
