package school_management_system.com.school_management_system.timetable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;

@Service
public class TimetableServiceImpl implements TimetableService {

    private final TimetableRepository timetableRepository;

    public TimetableServiceImpl(TimetableRepository timetableRepository) {
        this.timetableRepository = timetableRepository;
    }

    @Override
    public TimetableResponse create(TimetableRequest request) {
        Timetable timetable = new Timetable();
        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    public TimetableResponse getById(Long id) {
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));
        return toResponse(timetable);
    }

    @Override
    public PageResponse<TimetableResponse> getAll(int page, int size) {
        Page<Timetable> timetablePage = timetableRepository.findAll(PageRequest.of(page - 1, size));
        Page<TimetableResponse> responsePage = timetablePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public TimetableResponse update(Long id, TimetableRequest request) {
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));

        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        timetableRepository.deleteById(id);
    }

    private void applyRequest(Timetable timetable, TimetableRequest request) {
        timetable.setTitle(request.getTitle());
        timetable.setDayOfWeek(request.getDayOfWeek());
        timetable.setStartTime(request.getStartTime());
        timetable.setEndTime(request.getEndTime());
        timetable.setRoom(request.getRoom());
    }

    private TimetableResponse toResponse(Timetable timetable) {
        TimetableResponse response = new TimetableResponse();
        response.setId(timetable.getId());
        response.setTitle(timetable.getTitle());
        response.setDayOfWeek(timetable.getDayOfWeek());
        response.setStartTime(timetable.getStartTime());
        response.setEndTime(timetable.getEndTime());
        response.setRoom(timetable.getRoom());
        return response;
    }
}
