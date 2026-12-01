package school_management_system.com.school_management_system.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.user.Role;

@RestController
@RequestMapping("api/users")
public class AccountAdminController {

    private final AccountAdminService accountAdminService;

    public AccountAdminController(AccountAdminService accountAdminService) {
        this.accountAdminService = accountAdminService;
    }

    @Operation(summary = "Search accounts")
    @GetMapping
    public PageResponse<AccountResponse> search(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return accountAdminService.search(role, suspended, email, page, size);
    }

    @Operation(summary = "Suspend an account and end its sessions")
    @PatchMapping("/{userId}/suspend")
    public AccountResponse suspend(@PathVariable Long userId, @Valid @RequestBody SuspendAccountRequest request) {
        return accountAdminService.suspend(userId, request);
    }

    @Operation(summary = "Lift a suspension")
    @PatchMapping("/{userId}/reactivate")
    public AccountResponse reactivate(@PathVariable Long userId) {
        return accountAdminService.reactivate(userId);
    }

    @Operation(summary = "Void a password and email the owner a reset token")
    @PostMapping("/{userId}/password-reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resetPassword(@PathVariable Long userId) {
        accountAdminService.resetPassword(userId);
    }

    @Operation(summary = "Where an account is signed in")
    @GetMapping("/{userId}/sessions")
    public List<SessionResponse> getSessions(@PathVariable Long userId) {
        return accountAdminService.getSessions(userId);
    }

    @Operation(summary = "Sign an account out everywhere")
    @DeleteMapping("/{userId}/sessions")
    public void signOutEverywhere(@PathVariable Long userId) {
        accountAdminService.signOutEverywhere(userId);
    }
}
