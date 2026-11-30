package school_management_system.com.school_management_system.scholarship;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentScholarshipRepository extends JpaRepository<StudentScholarship, Long> {

    @EntityGraph(attributePaths = "scholarship")
    List<StudentScholarship> findByStudent_IdOrderByIdAsc(Long studentId);

    @EntityGraph(attributePaths = {"scholarship", "student"})
    List<StudentScholarship> findByStudent_IdInAndRevokedAtIsNullOrderByIdAsc(Collection<Long> studentIds);

    boolean existsByStudent_IdAndScholarship_IdAndRevokedAtIsNull(Long studentId, Long scholarshipId);
}
