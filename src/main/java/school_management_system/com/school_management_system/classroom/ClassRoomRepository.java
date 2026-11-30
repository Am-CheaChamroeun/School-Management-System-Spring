package school_management_system.com.school_management_system.classroom;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassRoomRepository extends JpaRepository<ClassRoom, Long> {

    List<ClassRoom> findByHomeroomTeacher_Id(Long teacherId);
}
