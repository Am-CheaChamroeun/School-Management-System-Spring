package school_management_system.com.school_management_system.announcement;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    // LEFT JOIN, not a.classRoom.id directly: that path would become an inner
    // join and silently drop every announcement with no class room - i.e. all
    // the school-wide ones.
    @Query("""
            SELECT a FROM Announcement a LEFT JOIN a.classRoom c
            WHERE a.audience IN :audiences OR c.id IN :classRoomIds
            """)
    Page<Announcement> findVisible(
            @Param("audiences") Collection<AnnouncementAudience> audiences,
            @Param("classRoomIds") Collection<Long> classRoomIds,
            Pageable pageable);
}
