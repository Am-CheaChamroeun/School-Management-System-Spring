package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.scholarship.ScholarshipApplier;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.feestructure.FeeStructure;
import school_management_system.com.school_management_system.feestructure.FeeStructureRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class FeeInvoiceGenerationSchedulerTest {

    @Mock
    private TermRepository termRepository;

    @Mock
    private FeeStructureRepository feeStructureRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private ScholarshipApplier scholarshipApplier;

    @InjectMocks
    private FeeInvoiceGenerationScheduler scheduler;

    private Term buildTerm() {
        Term term = new Term();
        term.setId(5L);
        term.setName("Fall 2026");
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        term.setCurrent(true);
        return term;
    }

    private FeeStructure buildFeeStructure(Term term) {
        FeeStructure feeStructure = new FeeStructure();
        feeStructure.setId(1L);
        feeStructure.setGradeLevel(5);
        feeStructure.setTerm(term);
        feeStructure.setDescription("Grade 5 Term Fee");
        feeStructure.setAmount(new BigDecimal("500.00"));
        return feeStructure;
    }

    @Test
    void shouldDoNothingWhenNoCurrentTermIsSet() {
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());

        scheduler.generateInvoicesForCurrentTerm();

        verify(feeStructureRepository, never()).findByTerm_Id(any());
    }

    @Test
    void shouldGenerateInvoicesForEveryStudentInTheGradeLevelWithoutOne() {
        Term term = buildTerm();
        FeeStructure feeStructure = buildFeeStructure(term);

        Student studentWithoutInvoice = new Student();
        studentWithoutInvoice.setId(1L);

        Student studentWithInvoiceAlready = new Student();
        studentWithInvoiceAlready.setId(2L);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(term));
        when(feeStructureRepository.findByTerm_Id(5L)).thenReturn(List.of(feeStructure));
        when(studentRepository.findByClassRoom_GradeLevel(5))
                .thenReturn(List.of(studentWithoutInvoice, studentWithInvoiceAlready));
        when(invoiceRepository.findStudentIdsInvoicedFor(1L)).thenReturn(Set.of(2L));

        scheduler.generateInvoicesForCurrentTerm();

        ArgumentCaptor<List<Invoice>> captor = ArgumentCaptor.forClass(List.class);
        verify(invoiceRepository).saveAll(captor.capture());

        List<Invoice> saved = captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getStudent().getId()).isEqualTo(1L);
        assertThat(saved.get(0).getFeeStructure().getId()).isEqualTo(1L);
        assertThat(saved.get(0).getAmount()).isEqualByComparingTo("500.00");
        assertThat(saved.get(0).getDescription()).isEqualTo("Grade 5 Term Fee");
        assertThat(saved.get(0).getDueDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(saved.get(0).getStatus()).isEqualTo(InvoiceStatus.UNPAID);
    }

    @Test
    void shouldNotDuplicateInvoicesWhenEveryStudentAlreadyHasOne() {
        Term term = buildTerm();
        FeeStructure feeStructure = buildFeeStructure(term);

        Student student = new Student();
        student.setId(1L);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(term));
        when(feeStructureRepository.findByTerm_Id(5L)).thenReturn(List.of(feeStructure));
        when(studentRepository.findByClassRoom_GradeLevel(5)).thenReturn(List.of(student));
        when(invoiceRepository.findStudentIdsInvoicedFor(1L)).thenReturn(Set.of(1L));

        scheduler.generateInvoicesForCurrentTerm();

        verify(invoiceRepository).saveAll(List.of());
    }
}
