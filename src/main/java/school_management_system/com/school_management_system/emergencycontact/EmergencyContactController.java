package school_management_system.com.school_management_system.emergencycontact;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/students/{studentId}/emergency-contacts")
public class EmergencyContactController {

    private final EmergencyContactService contactService;

    public EmergencyContactController(EmergencyContactService contactService) {
        this.contactService = contactService;
    }

    @Operation(summary = "Emergency contacts of a student, most urgent first")
    @GetMapping
    public List<EmergencyContactResponse> getAll(@PathVariable Long studentId) {
        return contactService.getAll(studentId);
    }

    @Operation(summary = "Add an emergency contact")
    @PostMapping
    public EmergencyContactResponse create(
            @PathVariable Long studentId, @Valid @RequestBody EmergencyContactRequest request) {
        return contactService.create(studentId, request);
    }

    @Operation(summary = "Change an emergency contact")
    @PutMapping("/{contactId}")
    public EmergencyContactResponse update(@PathVariable Long studentId, @PathVariable Long contactId,
            @Valid @RequestBody EmergencyContactRequest request) {
        return contactService.update(studentId, contactId, request);
    }

    @Operation(summary = "Remove an emergency contact")
    @DeleteMapping("/{contactId}")
    public void delete(@PathVariable Long studentId, @PathVariable Long contactId) {
        contactService.delete(studentId, contactId);
    }
}
