package school_management_system.com.school_management_system.user;

public interface UserAccountService {

    UserAccountResponse createTeacherAccount(CreateTeacherAccountRequest request);

    UserAccountResponse createStudentAccount(CreateStudentAccountRequest request);

    UserAccountResponse createGuardianAccount(CreateGuardianAccountRequest request);

    void changeOwnPassword(ChangePasswordRequest request);
}
