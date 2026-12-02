package school_management_system.com.school_management_system.term;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TermServiceImplTest {

    @Mock
    private TermRepository termRepository;

    @Mock
    private AcademicYearGuard academicYearGuard;

    @InjectMocks
    private TermServiceImpl termService;

    private Term buildTerm(Long id, boolean current) {
        Term term = new Term();
        term.setId(id);
        term.setName("Fall 2026");
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        term.setCurrent(current);
        return term;
    }

    @Test
    void shouldCreateAndReturnTerm() {
        TermRequest request = new TermRequest();
        request.setName("Fall 2026");
        request.setStartDate(LocalDate.of(2026, 9, 1));
        request.setEndDate(LocalDate.of(2026, 12, 15));

        when(termRepository.save(any(Term.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TermResponse result = termService.create(request);

        assertThat(result.getName()).isEqualTo("Fall 2026");
        assertThat(result.isCurrent()).isFalse();
    }

    @Test
    void shouldThrowWhenEndDateIsNotAfterStartDate() {
        TermRequest request = new TermRequest();
        request.setName("Fall 2026");
        request.setStartDate(LocalDate.of(2026, 9, 1));
        request.setEndDate(LocalDate.of(2026, 9, 1));

        assertThatThrownBy(() -> termService.create(request))
                .isInstanceOf(InvalidTermDateRangeException.class);
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(termRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> termService.getById(999L))
                .isInstanceOf(TermNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnCurrentTerm() {
        Term term = buildTerm(1L, true);
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(term));

        TermResponse result = termService.getCurrent();

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.isCurrent()).isTrue();
    }

    @Test
    void shouldThrowWhenNoTermIsCurrent() {
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> termService.getCurrent())
                .isInstanceOf(NoCurrentTermException.class);
    }

    @Test
    void shouldReturnAllTerms() {
        when(termRepository.findAll()).thenReturn(List.of(buildTerm(1L, false), buildTerm(2L, true)));

        List<TermResponse> result = termService.getAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void shouldDeactivatePreviousTermWhenActivatingANewOne() {
        Term previouslyCurrent = buildTerm(1L, true);
        Term toActivate = buildTerm(2L, false);

        when(termRepository.findById(2L)).thenReturn(Optional.of(toActivate));
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(previouslyCurrent));
        when(termRepository.save(any(Term.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TermResponse result = termService.activate(2L);

        assertThat(result.isCurrent()).isTrue();
        assertThat(previouslyCurrent.isCurrent()).isFalse();
        verify(termRepository).save(previouslyCurrent);
        verify(termRepository).save(toActivate);
    }

    @Test
    void shouldNotTouchOtherTermsWhenActivatingTheAlreadyCurrentOne() {
        Term alreadyCurrent = buildTerm(1L, true);

        when(termRepository.findById(1L)).thenReturn(Optional.of(alreadyCurrent));
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(alreadyCurrent));
        when(termRepository.save(any(Term.class))).thenAnswer(invocation -> invocation.getArgument(0));

        termService.activate(1L);

        verify(termRepository, org.mockito.Mockito.times(1)).save(any(Term.class));
    }

    @Test
    void shouldDeleteTerm() {
        termService.delete(1L);

        verify(termRepository).deleteById(1L);
    }

    @Test
    void shouldOpenRegistration() {
        Term term = buildTerm(1L, true);

        when(termRepository.findById(1L)).thenReturn(Optional.of(term));
        when(termRepository.save(any(Term.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TermResponse result = termService.openRegistration(1L);

        assertThat(result.isRegistrationOpen()).isTrue();
    }

    @Test
    void shouldCloseRegistration() {
        Term term = buildTerm(1L, true);
        term.setRegistrationOpen(true);

        when(termRepository.findById(1L)).thenReturn(Optional.of(term));
        when(termRepository.save(any(Term.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TermResponse result = termService.closeRegistration(1L);

        assertThat(result.isRegistrationOpen()).isFalse();
    }
}
