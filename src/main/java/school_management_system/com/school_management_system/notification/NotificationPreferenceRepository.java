package school_management_system.com.school_management_system.notification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

    List<NotificationPreference> findByUserId(Long userId);

    Optional<NotificationPreference> findByUserIdAndCategory(Long userId, NotificationCategory category);

    /** One statement, so two saves arriving together cannot collide. */
    @Modifying
    @Query(value = """
            insert into notification_preferences (user_id, category, in_app, email)
            values (:userId, :category, :inApp, :email)
            on conflict (user_id, category) do update set in_app = excluded.in_app, email = excluded.email
            """, nativeQuery = true)
    void put(@Param("userId") Long userId, @Param("category") String category,
            @Param("inApp") boolean inApp, @Param("email") boolean email);
}
