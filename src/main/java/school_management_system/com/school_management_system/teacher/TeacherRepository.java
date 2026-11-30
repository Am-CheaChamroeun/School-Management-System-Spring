package school_management_system.com.school_management_system.teacher;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    Optional<Teacher> findByUserId(Long userId);

    boolean existsByIdAndSubjects_Id(Long teacherId, Long subjectId);
}
