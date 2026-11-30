package school_management_system.com.school_management_system.grade;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeHistoryRepository extends JpaRepository<GradeHistoryEntry, Long> {

    List<GradeHistoryEntry> findByGradeIdOrderByIdAsc(Long gradeId);
}
