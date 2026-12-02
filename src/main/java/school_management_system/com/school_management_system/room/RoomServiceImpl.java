package school_management_system.com.school_management_system.room;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;

@Service
public class RoomServiceImpl implements RoomService {

    private final RoomRepository roomRepository;
    private final List<RoomSeatingRule> seatingRules;

    public RoomServiceImpl(RoomRepository roomRepository, List<RoomSeatingRule> seatingRules) {
        this.roomRepository = roomRepository;
        this.seatingRules = seatingRules;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomResponse> getAll() {
        return roomRepository.findAllByOrderByNameAscIdAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public RoomResponse create(RoomRequest request) {
        Room room = new Room();
        apply(room, request);
        return toResponse(roomRepository.saveAndFlush(room));
    }

    @Override
    @Transactional
    public RoomResponse update(Long id, RoomRequest request) {
        Room room = find(id);
        for (RoomSeatingRule rule : seatingRules) {
            long needed = rule.seatsNeeded(id);
            if (request.capacity() < needed) {
                throw ApiException.conflict("The room is booked for " + needed + " people");
            }
        }
        apply(room, request);
        return toResponse(roomRepository.saveAndFlush(room));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        roomRepository.delete(find(id));
    }

    //   ========================= Private Helper Methods ========================

    private Room find(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Room " + id + " was not found"));
    }

    private void apply(Room room, RoomRequest request) {
        room.setName(request.name().trim());
        room.setCapacity(request.capacity());
    }

    private RoomResponse toResponse(Room room) {
        return new RoomResponse(room.getId(), room.getName(), room.getCapacity());
    }
}
