package school_management_system.com.school_management_system.messaging;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.TeacherSummary;

@RestController
@RequestMapping("api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    public ConversationResponse start(@Valid @RequestBody StartConversationRequest request) {
        return conversationService.start(request);
    }

    @GetMapping
    public PageResponse<ConversationResponse> getMine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return conversationService.getMine(page, size);
    }

    @GetMapping("/contacts")
    public List<TeacherSummary> getContacts(@RequestParam Long studentId) {
        return conversationService.getContacts(studentId);
    }

    @GetMapping("/{id}/messages")
    public PageResponse<MessageResponse> getMessages(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return conversationService.getMessages(id, page, size);
    }

    @PostMapping("/{id}/messages")
    public MessageResponse sendMessage(@PathVariable Long id, @Valid @RequestBody SendMessageRequest request) {
        return conversationService.sendMessage(id, request);
    }

    @PatchMapping("/{id}/read")
    public void markAsRead(@PathVariable Long id) {
        conversationService.markAsRead(id);
    }
}
