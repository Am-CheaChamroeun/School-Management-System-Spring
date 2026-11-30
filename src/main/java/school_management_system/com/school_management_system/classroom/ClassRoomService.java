package school_management_system.com.school_management_system.classroom;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface ClassRoomService {

    @PreAuthorize("hasRole('ADMIN')")
    ClassRoomResponse create(ClassRoomRequest request);

    ClassRoomResponse getById(Long id);

    PageResponse<ClassRoomResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    ClassRoomResponse update(Long id, ClassRoomRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
