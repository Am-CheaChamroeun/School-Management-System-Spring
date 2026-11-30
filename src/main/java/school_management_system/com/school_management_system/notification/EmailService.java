package school_management_system.com.school_management_system.notification;

public interface EmailService {

    void send(String to, String subject, String body);
}
