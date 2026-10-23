package school_management_system.com.school_management_system.term;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TermRepository extends JpaRepository<Term, Long> {

    Optional<Term> findByCurrentTrue();
}
