package school_management_system.com.school_management_system.guardian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.StudentMeResponse;
import school_management_system.com.school_management_system.student.StudentResponse;
import school_management_system.com.school_management_system.student.StudentService;

@ExtendWith(MockitoExtension.class)
class ParentServiceImplTest {

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private StudentService studentService;

    @InjectMocks
    private ParentServiceImpl parentService;

    @Test
    void shouldReturnSummaryForEachLinkedChild() {
        StudentResponse profileA = new StudentResponse();
        profileA.setId(5L);
        profileA.setFirstName("Olivia");

        StudentMeResponse summaryA = new StudentMeResponse();
        summaryA.setProfile(profileA);

        StudentResponse profileB = new StudentResponse();
        profileB.setId(6L);
        profileB.setFirstName("Liam");

        StudentMeResponse summaryB = new StudentMeResponse();
        summaryB.setProfile(profileB);

        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(5L, 6L));
        when(studentService.getSummaryForGuardian(5L)).thenReturn(summaryA);
        when(studentService.getSummaryForGuardian(6L)).thenReturn(summaryB);

        ParentMeResponse result = parentService.getMe();

        assertThat(result.getChildren()).hasSize(2);
        assertThat(result.getChildren())
                .extracting(child -> child.getProfile().getId())
                .containsExactlyInAnyOrder(5L, 6L);

        verify(studentService).getSummaryForGuardian(5L);
        verify(studentService).getSummaryForGuardian(6L);
    }
}
