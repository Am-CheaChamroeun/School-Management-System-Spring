package school_management_system.com.school_management_system.student;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByUserId(Long userId);

    List<Student> findByClassRoom_GradeLevel(Integer gradeLevel);

    List<Student> findByClassRoom_Id(Long classRoomId);

    long countByClassRoom_Id(Long classRoomId);

    Page<Student> findByStatus(StudentStatus status, Pageable pageable);

    long countByStatus(StudentStatus status);
}
