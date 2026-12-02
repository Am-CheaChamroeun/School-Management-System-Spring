package school_management_system.com.school_management_system.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.ApplicationEventPublisher;
import java.util.UUID;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

@Service
public class AccountAdminServiceImpl implements AccountAdminService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final AccountAccess accountAccess;
    private final RefreshTokenStore refreshTokenStore;
    private final SessionRegistry sessions;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    public AccountAdminServiceImpl(
            UserRepository userRepository,
            StudentRepository studentRepository,
            AccountAccess accountAccess,
            RefreshTokenStore refreshTokenStore,
            SessionRegistry sessions,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.accountAccess = accountAccess;
        this.refreshTokenStore = refreshTokenStore;
        this.sessions = sessions;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> search(Role role, Boolean suspended, String email, int page, int size) {
        String fragment = email == null ? "" : email.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return PageResponse.from(userRepository
                .search(role, suspended, "%" + fragment + "%", Paging.of(page, size, Sort.by("id")))
                .map(AccountResponse::from));
    }

    @Override
    @Transactional
    public AccountResponse suspend(Long userId, SuspendAccountRequest request) {
        User user = find(userId);
        // Also keeps at least one working administrator.
        if (userId.equals(currentUserProvider.getPrincipal().getId())) {
            throw ApiException.conflict("You cannot suspend your own account");
        }
        if (user.getSuspendedAt() != null) {
            throw ApiException.conflict("This account is already suspended");
        }
        user.setSuspendedAt(LocalDateTime.now(clock));
        user.setSuspendedBy(currentUserProvider.getPrincipal().getId());
        user.setSuspensionReason(request.reason().trim());
        accountAccess.disable(user);
        return AccountResponse.from(user);
    }

    @Override
    @Transactional
    public AccountResponse reactivate(Long userId) {
        User user = find(userId);
        if (user.getSuspendedAt() == null) {
            throw ApiException.conflict("This account is not suspended");
        }
        user.setSuspendedAt(null);
        user.setSuspendedBy(null);
        user.setSuspensionReason(null);
        // A withdrawn student stays signed out until readmitted.
        boolean withdrawn = studentRepository.findByUserId(userId)
                .map(student -> student.getStatus() == StudentStatus.WITHDRAWN)
                .orElse(false);
        if (!withdrawn) {
            accountAccess.enable(user);
        }
        return AccountResponse.from(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionResponse> getSessions(Long userId) {
        find(userId);
        return sessions.list(userId, null);
    }

    @Override
    @Transactional
    public void signOutEverywhere(Long userId) {
        find(userId).invalidateTokens();
        refreshTokenStore.revokeAll(userId);
    }

    @Override
    @Transactional
    public void resetPassword(Long userId) {
        User user = find(userId);
        if (userId.equals(currentUserProvider.getPrincipal().getId())) {
            throw ApiException.conflict("Change your own password from your account settings");
        }
        if (!user.isEnabled()) {
            throw ApiException.conflict("This account cannot sign in; reactivate it first");
        }
        // Replaced with a random value nobody sees, so the old password stops working at once.
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setPasswordChangedAt(LocalDateTime.now(clock));
        user.invalidateTokens();
        refreshTokenStore.revokeAll(userId);
        eventPublisher.publishEvent(new PasswordResetRequestedEvent(userId));
    }

    private User find(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Account " + userId + " was not found"));
    }
}
