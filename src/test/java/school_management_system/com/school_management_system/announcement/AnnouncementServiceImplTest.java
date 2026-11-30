package school_management_system.com.school_management_system.announcement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class AnnouncementServiceImplTest {

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private AnnouncementServiceImpl announcementService;

    private void loggedInAs(Long userId, Role role) {
        User user = new User();
        user.setId(userId);
        user.setRole(role);
        when(currentUserProvider.getPrincipal()).thenReturn(new UserPrincipal(user));
    }

    private ClassRoom classRoom(Long id, Long homeroomTeacherId) {
        Teacher teacher = new Teacher();
        teacher.setId(homeroomTeacherId);

        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(id);
        classRoom.setName("Grade 10A");
        classRoom.setHomeroomTeacher(teacher);
        return classRoom;
    }

    private AnnouncementRequest request(AnnouncementAudience audience, Long classRoomId) {
        AnnouncementRequest request = new AnnouncementRequest();
        request.setTitle("School closed Friday");
        request.setBody("The school will be closed this Friday for maintenance.");
        request.setAudience(audience);
        request.setClassRoomId(classRoomId);
        return request;
    }

    private Announcement announcement(Long id, AnnouncementAudience audience, ClassRoom classRoom, Long authorUserId) {
        Announcement announcement = new Announcement();
        announcement.setId(id);
        announcement.setTitle("School closed Friday");
        announcement.setAudience(audience);
        announcement.setClassRoom(classRoom);
        announcement.setAuthorUserId(authorUserId);
        return announcement;
    }

    @Test
    void shouldCreateSchoolWideAnnouncementAsAdminAndPublishEvent() {
        loggedInAs(1L, Role.ADMIN);
        when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AnnouncementResponse result = announcementService.create(request(AnnouncementAudience.EVERYONE, null));

        assertThat(result.getAudience()).isEqualTo(AnnouncementAudience.EVERYONE);
        assertThat(result.getAuthorRole()).isEqualTo(Role.ADMIN);
        assertThat(result.getClassRoom()).isNull();

        ArgumentCaptor<AnnouncementPublishedEvent> eventCaptor = ArgumentCaptor.forClass(AnnouncementPublishedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().audience()).isEqualTo(AnnouncementAudience.EVERYONE);
        assertThat(eventCaptor.getValue().authorUserId()).isEqualTo(1L);
    }

    @Test
    void shouldRejectClassRoomAudienceWithoutClassRoomId() {
        assertThatThrownBy(() -> announcementService.create(request(AnnouncementAudience.CLASSROOM, null)))
                .isInstanceOf(InvalidAnnouncementAudienceException.class);

        verify(announcementRepository, never()).save(any());
    }

    @Test
    void shouldRejectClassRoomIdForNonClassRoomAudience() {
        assertThatThrownBy(() -> announcementService.create(request(AnnouncementAudience.STUDENTS, 3L)))
                .isInstanceOf(InvalidAnnouncementAudienceException.class);

        verify(announcementRepository, never()).save(any());
    }

    @Test
    void shouldLetTeacherPostToOwnHomeroomClass() {
        loggedInAs(20L, Role.TEACHER);
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(7L);
        when(classRoomRepository.findById(3L)).thenReturn(Optional.of(classRoom(3L, 7L)));
        when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AnnouncementResponse result = announcementService.create(request(AnnouncementAudience.CLASSROOM, 3L));

        assertThat(result.getClassRoom().getId()).isEqualTo(3L);
        assertThat(result.getAuthorRole()).isEqualTo(Role.TEACHER);
    }

    @Test
    void shouldStopTeacherPostingToAnotherTeachersClass() {
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(7L);
        when(classRoomRepository.findById(3L)).thenReturn(Optional.of(classRoom(3L, 99L)));

        assertThatThrownBy(() -> announcementService.create(request(AnnouncementAudience.CLASSROOM, 3L)))
                .isInstanceOf(AccessDeniedException.class);

        verify(announcementRepository, never()).save(any());
    }

    @Test
    void shouldStopTeacherPostingSchoolWide() {
        when(currentUserProvider.isTeacher()).thenReturn(true);

        assertThatThrownBy(() -> announcementService.create(request(AnnouncementAudience.EVERYONE, null)))
                .isInstanceOf(AccessDeniedException.class);

        verify(announcementRepository, never()).save(any());
    }

    @Test
    void shouldBuildStudentFeedFromOwnRoleAndOwnClassRoom() {
        loggedInAs(30L, Role.STUDENT);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        Student student = new Student();
        student.setId(5L);
        student.setClassRoom(classRoom(3L, 7L));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));
        when(announcementRepository.findVisible(anyCollection(), anyCollection(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(announcement(1L, AnnouncementAudience.STUDENTS, null, 1L))));

        PageResponse<AnnouncementResponse> result = announcementService.getMyFeed(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(announcementRepository).findVisible(
                eq(List.of(AnnouncementAudience.EVERYONE, AnnouncementAudience.STUDENTS)),
                eq(Set.of(3L)),
                any(Pageable.class));
    }

    @Test
    void shouldHideOtherClassRoomsAnnouncementFromParentAsNotFound() {
        loggedInAs(40L, Role.PARENT);
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L));
        Student child = new Student();
        child.setId(5L);
        child.setClassRoom(classRoom(3L, 7L));
        when(studentRepository.findAllById(Set.of(5L))).thenReturn(List.of(child));
        when(announcementRepository.findById(9L))
                .thenReturn(Optional.of(announcement(9L, AnnouncementAudience.CLASSROOM, classRoom(4L, 8L), 1L)));

        assertThatThrownBy(() -> announcementService.getById(9L))
                .isInstanceOf(AnnouncementNotFoundException.class);
    }

    @Test
    void shouldStopTeacherDeletingSomeoneElsesAnnouncement() {
        loggedInAs(20L, Role.TEACHER);
        when(announcementRepository.findById(9L))
                .thenReturn(Optional.of(announcement(9L, AnnouncementAudience.EVERYONE, null, 1L)));

        assertThatThrownBy(() -> announcementService.delete(9L))
                .isInstanceOf(AccessDeniedException.class);

        verify(announcementRepository, never()).delete(any());
    }

    @Test
    void shouldLetAdminDeleteAnyAnnouncement() {
        loggedInAs(1L, Role.ADMIN);
        Announcement announcement = announcement(9L, AnnouncementAudience.CLASSROOM, classRoom(3L, 7L), 20L);
        when(announcementRepository.findById(9L)).thenReturn(Optional.of(announcement));

        announcementService.delete(9L);

        verify(announcementRepository).delete(announcement);
    }
}
