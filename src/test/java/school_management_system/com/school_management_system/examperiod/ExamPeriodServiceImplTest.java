package school_management_system.com.school_management_system.examperiod;

import org.mockito.Spy;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class ExamPeriodServiceImplTest {

    @Mock
    private ExamPeriodRepository examPeriodRepository;

    @Mock
    private TermRepository termRepository;

    @Mock
    private AcademicYearGuard academicYearGuard;

    @Spy
    private java.util.List<PeriodChangeRule> changeRules = new java.util.ArrayList<>();

    @InjectMocks
    private ExamPeriodServiceImpl examPeriodService;

    private Term term(Long id) {
        Term term = new Term();
        term.setId(id);
        term.setName("Fall 2026");
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        return term;
    }

    private ExamPeriodRequest request(LocalDate start, LocalDate end) {
        ExamPeriodRequest request = new ExamPeriodRequest();
        request.setTermId(1L);
        request.setExamType(ExamType.FINAL);
        request.setName("Final Exams Week");
        request.setStartDate(start);
        request.setEndDate(end);
        return request;
    }

    @Test
    void shouldCreateExamPeriodWithinTermRange() {
        when(termRepository.findById(1L)).thenReturn(Optional.of(term(1L)));
        when(examPeriodRepository.save(any(ExamPeriod.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ExamPeriodResponse result = examPeriodService.create(
                request(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5)));

        assertThat(result.getName()).isEqualTo("Final Exams Week");
        assertThat(result.getExamType()).isEqualTo(ExamType.FINAL);
        assertThat(result.getTerm().getId()).isEqualTo(1L);
    }

    @Test
    void shouldThrowWhenTermDoesNotExist() {
        ExamPeriodRequest request = request(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));
        request.setTermId(999L);

        when(termRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> examPeriodService.create(request))
                .isInstanceOf(TermNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowWhenEndDateBeforeStartDate() {
        when(termRepository.findById(1L)).thenReturn(Optional.of(term(1L)));

        ExamPeriodRequest request = request(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> examPeriodService.create(request))
                .isInstanceOf(InvalidExamPeriodDateRangeException.class);

        verify(examPeriodRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenExamPeriodStartsBeforeTermStarts() {
        when(termRepository.findById(1L)).thenReturn(Optional.of(term(1L)));

        ExamPeriodRequest request = request(LocalDate.of(2026, 8, 20), LocalDate.of(2026, 9, 5));

        assertThatThrownBy(() -> examPeriodService.create(request))
                .isInstanceOf(ExamPeriodOutsideTermRangeException.class);

        verify(examPeriodRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenExamPeriodEndsAfterTermEnds() {
        when(termRepository.findById(1L)).thenReturn(Optional.of(term(1L)));

        ExamPeriodRequest request = request(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20));

        assertThatThrownBy(() -> examPeriodService.create(request))
                .isInstanceOf(ExamPeriodOutsideTermRangeException.class);

        verify(examPeriodRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(examPeriodRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> examPeriodService.getById(999L))
                .isInstanceOf(ExamPeriodNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldFilterByTermWhenProvided() {
        when(examPeriodRepository.findByTerm_Id(1L)).thenReturn(List.of());

        examPeriodService.getAll(1L);

        verify(examPeriodRepository).findByTerm_Id(1L);
        verify(examPeriodRepository, never()).findAll();
    }

    @Test
    void shouldReturnAllExamPeriodsWhenNoTermFilter() {
        when(examPeriodRepository.findAll()).thenReturn(List.of());

        examPeriodService.getAll(null);

        verify(examPeriodRepository).findAll();
    }

    @Test
    void shouldDeleteExamPeriod() {
        when(examPeriodRepository.existsById(1L)).thenReturn(true);

        examPeriodService.delete(1L);

        verify(examPeriodRepository).deleteById(1L);
    }

    @Test
    void shouldThrowWhenDeletingMissingExamPeriod() {
        when(examPeriodRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> examPeriodService.delete(999L))
                .isInstanceOf(ExamPeriodNotFoundException.class)
                .hasMessageContaining("999");

        verify(examPeriodRepository, never()).deleteById(any());
    }
}
