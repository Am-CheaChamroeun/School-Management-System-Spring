package school_management_system.com.school_management_system.user;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    List<User> findByRole(Role role);

    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:suspended is null
                  or (:suspended = true and u.suspendedAt is not null)
                  or (:suspended = false and u.suspendedAt is null))
              and lower(u.email) like :email escape '\\'
            """)
    Page<User> search(@Param("role") Role role, @Param("suspended") Boolean suspended,
            @Param("email") String emailPattern, Pageable pageable);
}
