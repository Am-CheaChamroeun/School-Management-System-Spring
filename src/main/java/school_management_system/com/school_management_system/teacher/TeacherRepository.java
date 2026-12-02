package school_management_system.com.school_management_system.teacher;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Set;
import java.util.Collection;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {

    Optional<Teacher> findByUserId(Long userId);

    boolean existsByIdAndSubjects_Id(Long teacherId, Long subjectId);

    /** Which of these lower-case emails a teacher already has. */
    @Query("select lower(t.email) from Teacher t where lower(t.email) in :emails")
    Set<String> findEmailsInUse(@Param("emails") Collection<String> emails);
}
