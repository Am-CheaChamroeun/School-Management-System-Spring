package school_management_system.com.school_management_system.user;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/users")
public class UserAccountController {

    private final UserAccountService userAccountService;

    public UserAccountController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Operation(summary = "Create login for a teacher profile; one per profile")
    @PostMapping("/teacher-accounts")
    public UserAccountResponse createTeacherAccount(@Valid @RequestBody CreateTeacherAccountRequest request) {
        return userAccountService.createTeacherAccount(request);
    }

    @Operation(summary = "Create login for a student profile; one per profile")
    @PostMapping("/student-accounts")
    public UserAccountResponse createStudentAccount(@Valid @RequestBody CreateStudentAccountRequest request) {
        return userAccountService.createStudentAccount(request);
    }

    @Operation(summary = "Create PARENT login for a guardian; one per profile")
    @PostMapping("/guardian-accounts")
    public UserAccountResponse createGuardianAccount(@Valid @RequestBody CreateGuardianAccountRequest request) {
        return userAccountService.createGuardianAccount(request);
    }

    @Operation(summary = "Change own password; current password required; signs out everywhere")
    @PatchMapping("/me/password")
    public void changeOwnPassword(@Valid @RequestBody ChangePasswordRequest request) {
        userAccountService.changeOwnPassword(request);
    }
}
