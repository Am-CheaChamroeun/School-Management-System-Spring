package school_management_system.com.school_management_system.auth;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

@Component
class PasswordResetMailer {

    private final UserRepository userRepository;
    private final PasswordResetSender sender;

    PasswordResetMailer(UserRepository userRepository, PasswordResetSender sender) {
        this.userRepository = userRepository;
        this.sender = sender;
    }

    @Async
    @TransactionalEventListener
    public void on(PasswordResetRequestedEvent event) {
        userRepository.findById(event.userId()).filter(User::isEnabled).ifPresent(sender::send);
    }
}
