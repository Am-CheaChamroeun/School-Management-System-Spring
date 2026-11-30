package school_management_system.com.school_management_system.holiday;

import java.util.ArrayList;
import org.mockito.Spy;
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

@ExtendWith(MockitoExtension.class)
class HolidayServiceImplTest {

    @Mock
    private HolidayRepository holidayRepository;

    @Spy
    private List<HolidayRule> holidayRules = new ArrayList<>();

    @InjectMocks
    private HolidayServiceImpl holidayService;

    private Holiday buildHoliday(Long id) {
        Holiday holiday = new Holiday();
        holiday.setId(id);
        holiday.setName("Pchum Ben");
        holiday.setStartDate(LocalDate.of(2026, 10, 10));
        holiday.setEndDate(LocalDate.of(2026, 10, 12));
        holiday.setDescription("Ancestors' festival");
        return holiday;
    }

    private HolidayRequest request(LocalDate start, LocalDate end) {
        HolidayRequest request = new HolidayRequest();
        request.setName("Pchum Ben");
        request.setStartDate(start);
        request.setEndDate(end);
        request.setDescription("Ancestors' festival");
        return request;
    }

    @Test
    void shouldCreateAndReturnHoliday() {
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HolidayResponse result = holidayService.create(
                request(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 12)));

        assertThat(result.getName()).isEqualTo("Pchum Ben");
        assertThat(result.getStartDate()).isEqualTo(LocalDate.of(2026, 10, 10));
    }

    @Test
    void shouldThrowWhenEndDateBeforeStartDate() {
        HolidayRequest request = request(LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 10));

        assertThatThrownBy(() -> holidayService.create(request))
                .isInstanceOf(InvalidHolidayDateRangeException.class);

        verify(holidayRepository, never()).save(any());
    }

    @Test
    void shouldAllowSingleDayHolidayWhenDatesAreEqual() {
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HolidayResponse result = holidayService.create(
                request(LocalDate.of(2026, 10, 10), LocalDate.of(2026, 10, 10)));

        assertThat(result.getStartDate()).isEqualTo(result.getEndDate());
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(holidayRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> holidayService.getById(999L))
                .isInstanceOf(HolidayNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnAllHolidays() {
        when(holidayRepository.findAll()).thenReturn(List.of(buildHoliday(1L), buildHoliday(2L)));

        List<HolidayResponse> result = holidayService.getAll();

        assertThat(result).hasSize(2);
    }

    @Test
    void shouldUpdateHoliday() {
        Holiday holiday = buildHoliday(1L);

        when(holidayRepository.findById(1L)).thenReturn(Optional.of(holiday));
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HolidayResponse result = holidayService.update(
                1L, request(LocalDate.of(2026, 10, 9), LocalDate.of(2026, 10, 11)));

        assertThat(result.getStartDate()).isEqualTo(LocalDate.of(2026, 10, 9));
    }

    @Test
    void shouldDeleteHoliday() {
        when(holidayRepository.existsById(1L)).thenReturn(true);

        holidayService.delete(1L);

        verify(holidayRepository).deleteById(1L);
    }

    @Test
    void shouldThrowWhenDeletingMissingHoliday() {
        when(holidayRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> holidayService.delete(999L))
                .isInstanceOf(HolidayNotFoundException.class)
                .hasMessageContaining("999");

        verify(holidayRepository, never()).deleteById(any());
    }
}
