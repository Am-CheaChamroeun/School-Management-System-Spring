package school_management_system.com.school_management_system.announcement;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.PageRequest;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

/**
 * Proves findVisible - the query behind every non-admin feed - against a real
 * Postgres. AnnouncementServiceImplTest mocks the repository, so it can't
 * catch the query itself being wrong (e.g. an inner join dropping
 * school-wide announcements).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class AnnouncementRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private ClassRoomRepository classRoomRepository;

    @Autowired
    private UserRepository userRepository;

    private User author;
    private ClassRoom ownClassRoom;
    private ClassRoom otherClassRoom;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setEmail("admin." + UUID.randomUUID() + "@school.local");
        user.setPasswordHash("hash");
        user.setRole(Role.ADMIN);
        user.setCreatedAt(LocalDateTime.now());
        author = userRepository.save(user);

        ownClassRoom = saveClassRoom("Grade 10A");
        otherClassRoom = saveClassRoom("Grade 10B");
    }

    private ClassRoom saveClassRoom(String name) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(name);
        classRoom.setGradeLevel(10);
        classRoom.setCapacity(30);
        return classRoomRepository.save(classRoom);
    }

    private Announcement save(String title, AnnouncementAudience audience, ClassRoom classRoom) {
        Announcement announcement = new Announcement();
        announcement.setTitle(title);
        announcement.setBody("Body");
        announcement.setAudience(audience);
        announcement.setClassRoom(classRoom);
        announcement.setAuthorUserId(author.getId());
        announcement.setAuthorRole(Role.ADMIN);
        announcement.setCreatedAt(LocalDateTime.now());
        return announcementRepository.save(announcement);
    }

    private List<String> visibleTitles(List<AnnouncementAudience> audiences, Set<Long> classRoomIds) {
        return announcementRepository.findVisible(audiences, classRoomIds, PageRequest.of(0, 20)).stream()
                .map(Announcement::getTitle)
                .toList();
    }

    @Test
    void shouldReturnOwnRoleSchoolWideAndOwnClassRoomAnnouncementsOnly() {
        save("Everyone", AnnouncementAudience.EVERYONE, null);
        save("Students", AnnouncementAudience.STUDENTS, null);
        save("Teachers", AnnouncementAudience.TEACHERS, null);
        save("Own class", AnnouncementAudience.CLASSROOM, ownClassRoom);
        save("Other class", AnnouncementAudience.CLASSROOM, otherClassRoom);

        List<String> titles = visibleTitles(
                List.of(AnnouncementAudience.EVERYONE, AnnouncementAudience.STUDENTS), Set.of(ownClassRoom.getId()));

        assertThat(titles).containsExactlyInAnyOrder("Everyone", "Students", "Own class");
    }

    @Test
    void shouldStillReturnSchoolWideAnnouncementsWhenUserHasNoClassRoom() {
        save("Everyone", AnnouncementAudience.EVERYONE, null);
        save("Own class", AnnouncementAudience.CLASSROOM, ownClassRoom);

        List<String> titles = visibleTitles(
                List.of(AnnouncementAudience.EVERYONE, AnnouncementAudience.STUDENTS), Set.of());

        assertThat(titles).containsExactly("Everyone");
    }
}
