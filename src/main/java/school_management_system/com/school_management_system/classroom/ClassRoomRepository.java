package school_management_system.com.school_management_system.classroom;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ClassRoomRepository extends JpaRepository<ClassRoom, Long> {

    List<ClassRoom> findByHomeroomTeacher_Id(Long teacherId);

    /** Locks the row, so two requests cannot both take the last seat. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClassRoom c where c.id = :id")
    Optional<ClassRoom> findByIdForUpdate(@Param("id") Long id);
}
