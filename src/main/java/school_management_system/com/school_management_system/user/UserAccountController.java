package school_management_system.com.school_management_system.user;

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

    @PostMapping("/teacher-accounts")
    public UserAccountResponse createTeacherAccount(@Valid @RequestBody CreateTeacherAccountRequest request) {
        return userAccountService.createTeacherAccount(request);
    }

    @PostMapping("/student-accounts")
    public UserAccountResponse createStudentAccount(@Valid @RequestBody CreateStudentAccountRequest request) {
        return userAccountService.createStudentAccount(request);
    }

    @PostMapping("/guardian-accounts")
    public UserAccountResponse createGuardianAccount(@Valid @RequestBody CreateGuardianAccountRequest request) {
        return userAccountService.createGuardianAccount(request);
    }

    @PatchMapping("/me/password")
    public void changeOwnPassword(@Valid @RequestBody ChangePasswordRequest request) {
        userAccountService.changeOwnPassword(request);
    }
}
