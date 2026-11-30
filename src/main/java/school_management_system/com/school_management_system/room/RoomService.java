package school_management_system.com.school_management_system.room;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface RoomService {

    List<RoomResponse> getAll();

    @PreAuthorize("hasRole('ADMIN')")
    RoomResponse create(RoomRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    RoomResponse update(Long id, RoomRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
