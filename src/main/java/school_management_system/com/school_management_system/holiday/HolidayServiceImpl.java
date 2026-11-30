package school_management_system.com.school_management_system.holiday;

import java.util.List;

import school_management_system.com.school_management_system.common.response.ListOrder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

@Service
public class HolidayServiceImpl implements HolidayService {

    private final HolidayRepository holidayRepository;

    private final List<HolidayRule> holidayRules;

    public HolidayServiceImpl(HolidayRepository holidayRepository, List<HolidayRule> holidayRules) {
        this.holidayRepository = holidayRepository;
        this.holidayRules = holidayRules;
    }

    @Override
    @Transactional
    public HolidayResponse create(HolidayRequest request) {
        validateDateRange(request);
        holidayRules.forEach(rule -> rule.assertNothingBooked(request.getStartDate(), request.getEndDate()));

        Holiday holiday = new Holiday();
        holiday.setName(request.getName());
        holiday.setStartDate(request.getStartDate());
        holiday.setEndDate(request.getEndDate());
        holiday.setDescription(request.getDescription());

        Holiday saved = holidayRepository.save(holiday);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public HolidayResponse getById(Long id) {
        return toResponse(findHoliday(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HolidayResponse> getAll() {
        return holidayRepository.findAll().stream()
                .map(this::toResponse)
                .sorted(ListOrder.by(HolidayResponse::getStartDate, HolidayResponse::getId))
                .toList();
    }

    @Override
    @Transactional
    public HolidayResponse update(Long id, HolidayRequest request) {
        validateDateRange(request);
        holidayRules.forEach(rule -> rule.assertNothingBooked(request.getStartDate(), request.getEndDate()));

        Holiday holiday = findHoliday(id);
        holiday.setName(request.getName());
        holiday.setStartDate(request.getStartDate());
        holiday.setEndDate(request.getEndDate());
        holiday.setDescription(request.getDescription());

        Holiday saved = holidayRepository.save(holiday);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!holidayRepository.existsById(id)) {
            throw new HolidayNotFoundException(id);
        }
        holidayRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void validateDateRange(HolidayRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidHolidayDateRangeException("endDate cannot be before startDate");
        }
    }

    private Holiday findHoliday(Long id) {
        return holidayRepository.findById(id)
                .orElseThrow(() -> new HolidayNotFoundException(id));
    }

    private HolidayResponse toResponse(Holiday holiday) {
        HolidayResponse response = new HolidayResponse();
        response.setId(holiday.getId());
        response.setName(holiday.getName());
        response.setStartDate(holiday.getStartDate());
        response.setEndDate(holiday.getEndDate());
        response.setDescription(holiday.getDescription());
        return response;
    }
}
