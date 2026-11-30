package school_management_system.com.school_management_system.feestructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class FeeStructureServiceImplTest {

    @Mock
    private FeeStructureRepository feeStructureRepository;

    @Mock
    private TermRepository termRepository;

    @InjectMocks
    private FeeStructureServiceImpl feeStructureService;

    private Term buildTerm() {
        Term term = new Term();
        term.setId(5L);
        term.setName("Fall 2026");
        term.setStartDate(LocalDate.of(2026, 9, 1));
        term.setEndDate(LocalDate.of(2026, 12, 15));
        return term;
    }

    @Test
    void shouldCreateAndReturnFeeStructure() {
        FeeStructureRequest request = new FeeStructureRequest();
        request.setGradeLevel(5);
        request.setTermId(5L);
        request.setDescription("Grade 5 Term Fee");
        request.setAmount(new BigDecimal("500.00"));

        when(termRepository.findById(5L)).thenReturn(Optional.of(buildTerm()));
        when(feeStructureRepository.save(any(FeeStructure.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FeeStructureResponse result = feeStructureService.create(request);

        assertThat(result.getGradeLevel()).isEqualTo(5);
        assertThat(result.getTerm().getId()).isEqualTo(5L);
        assertThat(result.getDescription()).isEqualTo("Grade 5 Term Fee");
        assertThat(result.getAmount()).isEqualByComparingTo("500.00");
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentTerm() {
        FeeStructureRequest request = new FeeStructureRequest();
        request.setGradeLevel(5);
        request.setTermId(999L);
        request.setDescription("Grade 5 Term Fee");
        request.setAmount(new BigDecimal("500.00"));

        when(termRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> feeStructureService.create(request))
                .isInstanceOf(TermNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(feeStructureRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> feeStructureService.getById(999L))
                .isInstanceOf(FeeStructureNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedFeeStructures() {
        FeeStructure feeStructure = new FeeStructure();
        feeStructure.setId(1L);
        feeStructure.setGradeLevel(5);
        feeStructure.setTerm(buildTerm());
        feeStructure.setDescription("Grade 5 Term Fee");
        feeStructure.setAmount(new BigDecimal("500.00"));

        Page<FeeStructure> page = new PageImpl<>(List.of(feeStructure), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(feeStructureRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<FeeStructureResponse> result = feeStructureService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
    }

    @Test
    void shouldDeleteFeeStructure() {
        feeStructureService.delete(1L);

        verify(feeStructureRepository).deleteById(1L);
    }
}
