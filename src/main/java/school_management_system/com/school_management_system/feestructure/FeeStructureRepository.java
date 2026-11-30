package school_management_system.com.school_management_system.feestructure;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeStructureRepository extends JpaRepository<FeeStructure, Long> {

    List<FeeStructure> findByTerm_Id(Long termId);
}
