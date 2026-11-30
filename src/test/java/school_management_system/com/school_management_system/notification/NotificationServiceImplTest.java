package school_management_system.com.school_management_system.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private InAppNotificationRepository notificationRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private NotificationMutes mutes;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    private UserPrincipal principalWithId(Long id) {
        User user = new User();
        user.setId(id);
        user.setEmail("user" + id + "@school.edu");
        user.setRole(Role.STUDENT);
        return new UserPrincipal(user);
    }

    private InAppNotification buildNotification(Long id, Long recipientId) {
        InAppNotification notification = new InAppNotification();
        notification.setId(id);
        notification.setRecipientId(recipientId);
        notification.setType(NotificationType.GRADE_POSTED);
        notification.setMessage("A new grade was posted");
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.of(2026, 10, 1, 9, 0));
        return notification;
    }

    @Test
    void shouldSaveNewNotification() {
        notificationService.notify(10L, NotificationType.INVOICE_OVERDUE, "Your invoice is overdue");

        ArgumentCaptor<InAppNotification> captor = ArgumentCaptor.forClass(InAppNotification.class);
        verify(notificationRepository).save(captor.capture());

        InAppNotification saved = captor.getValue();
        assertThat(saved.getRecipientId()).isEqualTo(10L);
        assertThat(saved.getType()).isEqualTo(NotificationType.INVOICE_OVERDUE);
        assertThat(saved.getMessage()).isEqualTo("Your invoice is overdue");
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldReturnOnlyCallersOwnNotifications() {
        InAppNotification notification = buildNotification(1L, 7L);
        Page<InAppNotification> page = new PageImpl<>(List.of(notification), PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id")), 1);

        when(currentUserProvider.getPrincipal()).thenReturn(principalWithId(7L));
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(7L, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"))))
                .thenReturn(page);

        PageResponse<NotificationResponse> result = notificationService.getMyNotifications(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getData().get(0).getId()).isEqualTo(1L);
        assertThat(result.getData().get(0).getMessage()).isEqualTo("A new grade was posted");
    }

    @Test
    void shouldMarkOwnNotificationAsRead() {
        InAppNotification notification = buildNotification(1L, 7L);

        when(notificationRepository.findById(1L)).thenReturn(Optional.of(notification));
        when(currentUserProvider.getPrincipal()).thenReturn(principalWithId(7L));
        when(notificationRepository.save(any(InAppNotification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse result = notificationService.markAsRead(1L);

        assertThat(result.isRead()).isTrue();
    }

    @Test
    void shouldDenyMarkingSomeoneElsesNotificationAsRead() {
        InAppNotification notification = buildNotification(1L, 7L);

        when(notificationRepository.findById(1L)).thenReturn(Optional.of(notification));
        when(currentUserProvider.getPrincipal()).thenReturn(principalWithId(99L));

        assertThatThrownBy(() -> notificationService.markAsRead(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldThrowWhenNotificationDoesNotExist() {
        when(notificationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.markAsRead(999L))
                .isInstanceOf(NotificationNotFoundException.class)
                .hasMessageContaining("999");
    }
}
